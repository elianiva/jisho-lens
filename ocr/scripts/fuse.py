"""Fold the arithmetic around the convolutions into their weights. Run once, after pack_models.py:

    uv run --with onnx --with numpy python ocr/scripts/fuse.py apps/android/src/main/assets/ocr

PP-OCRv5's backbone follows each convolution with a bias, a learned scale, and a learned offset,
each a node of its own that walks the whole feature map. ONNX Runtime does not fold them, because
the scales have the shape [1]. This does, and the models answer the same up to float rounding.

det.onnx also drops its pixel arithmetic: the first convolution takes the RGBA planes as they are.
Its weights hold the scale and the BGR order, and the weight of alpha, which is 255 in an opaque
picture, holds the mean. Past the edge alpha is 0, as the padding was before.
"""

import sys
from collections import defaultdict
from pathlib import Path

import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper

DIR = Path(sys.argv[1])


class Graph:
    def __init__(self, model):
        self.graph = model.graph
        self.outputs = {o.name for o in self.graph.output}
        self.values = {i.name: numpy_helper.to_array(i) for i in self.graph.initializer}
        for node in list(self.graph.node):
            if node.op_type == "Constant" and node.attribute[0].name == "value":
                self.values[node.output[0]] = numpy_helper.to_array(node.attribute[0].t)
                self.graph.node.remove(node)
        self.fresh = 0
        self.index()

    def index(self):
        self.maker = {o: n for n in self.graph.node for o in n.output}
        self.users = defaultdict(list)
        for node in self.graph.node:
            for name in node.input:
                self.users[name].append(node)

    def constant(self, value, like):
        self.fresh += 1
        name = f"{like}_fused{self.fresh}"
        self.values[name] = np.asarray(value, np.float32)
        return name

    def bypass(self, node, name):
        """Removes `node`, whose users take `name` instead."""
        out = node.output[0]
        assert out not in self.outputs
        for user in self.users[out]:
            for i, used in enumerate(user.input):
                if used == out:
                    user.input[i] = name
        self.graph.node.remove(node)
        self.index()

    def only_user(self, name):
        users = self.users[name]
        return users[0] if len(users) == 1 and name not in self.outputs else None

    def save(self, model, path):
        used = {name for node in self.graph.node for name in node.input}
        for node in self.graph.node:
            for a in node.attribute:
                if a.type == onnx.AttributeProto.GRAPH:
                    used |= {name for inner in a.g.node for name in inner.input}
        del self.graph.initializer[:]
        for name, value in self.values.items():
            if name in used:
                self.graph.initializer.append(numpy_helper.from_array(np.asarray(value, order="C"), name))
        del self.graph.value_info[:]
        model.ir_version = max(model.ir_version, 8)  # Before 4, each weight must also be an input.
        onnx.checker.check_model(model)
        onnx.save(model, path)


def fold_constants(g):
    for node in list(g.graph.node):
        if node.op_type == "Identity" and node.output[0] not in g.outputs:
            if node.input[0] in g.values:
                g.values[node.output[0]] = g.values[node.input[0]]
                g.graph.node.remove(node)
            else:
                g.bypass(node, node.input[0])
        elif node.op_type == "Reshape" and all(i in g.values for i in node.input):
            g.values[node.output[0]] = g.values[node.input[0]].reshape(g.values[node.input[1]])
            g.graph.node.remove(node)
    g.index()


def per_channel(value, channels):
    """`value` as one number per channel of an NCHW tensor, or None when it is something else."""
    if value.size == 1:
        return np.full(channels, value.ravel()[0], np.float64)
    if value.size == channels and value.ndim >= 3 and value.shape[-3] == channels:
        return value.ravel().astype(np.float64)
    return None


def operand(g, node, source):
    """The constant that `node` combines `source` with."""
    others = [i for i in node.input if i != source]
    return g.values.get(others[0]) if len(others) == 1 else None


def fold_after(g):
    """Convolution, then batch norm, constant scales, and constant offsets: one convolution."""
    for conv in [n for n in g.graph.node if n.op_type in ("Conv", "ConvTranspose")]:
        weight = g.values[conv.input[1]].astype(np.float64)
        group = next((a.i for a in conv.attribute if a.name == "group"), 1)
        axis = 1 if conv.op_type == "ConvTranspose" else 0
        channels = weight.shape[1] * group if axis else weight.shape[0]
        if axis and group != 1:
            continue
        bias = g.values[conv.input[2]].astype(np.float64) if len(conv.input) > 2 else np.zeros(channels)
        changed = False
        while (node := g.only_user(conv.output[0])) is not None:
            if node.op_type == "BatchNormalization":
                gamma, beta, mean, var = (g.values[i].astype(np.float64) for i in node.input[1:5])
                eps = next((a.f for a in node.attribute if a.name == "epsilon"), 1e-5)
                scale = gamma / np.sqrt(var + eps)
                offset = beta - mean * scale
            elif node.op_type in ("Mul", "Add"):
                value = operand(g, node, conv.output[0])
                value = None if value is None else per_channel(value, channels)
                if value is None:
                    break
                scale, offset = (value, 0) if node.op_type == "Mul" else (np.ones(channels), value)
            else:
                break
            weight = weight * scale.reshape([-1 if i == axis else 1 for i in range(4)])
            bias = bias * scale + offset
            g.bypass(node, conv.output[0])
            changed = True
        if changed:
            inputs = [conv.input[0], g.constant(weight, conv.input[1]), g.constant(bias, conv.input[1])]
            del conv.input[:]
            conv.input.extend(inputs)


def fold_before(g):
    """A scale and an offset before a convolution. The offset stays where padding would lose it."""
    for conv in [n for n in g.graph.node if n.op_type == "Conv"]:
        add = g.maker.get(conv.input[0])
        if add is None or add.op_type != "Add" or g.only_user(add.output[0]) is None:
            continue
        mul = next((g.maker[i] for i in add.input if i in g.maker), None)
        if mul is None or mul.op_type != "Mul" or g.only_user(mul.output[0]) is None:
            continue
        offset = operand(g, add, mul.output[0])
        source = next((i for i in mul.input if i not in g.values), None)
        scale = operand(g, mul, source)
        if offset is None or scale is None or offset.size != 1 or scale.size != 1 or not scale.item():
            continue
        weight = g.values[conv.input[1]].astype(np.float64) * scale.item()
        inputs = [conv.input[0], g.constant(weight, conv.input[1]), *conv.input[2:]]
        shift = offset.item() / scale.item()
        pads = next((list(a.ints) for a in conv.attribute if a.name == "pads"), [0])
        g.bypass(mul, source)
        if any(pads):
            name = g.constant(np.array([shift]), "offset")
            del add.input[:]
            add.input.extend([source, name])
            g.index()
        else:
            bias = g.values[conv.input[2]] if len(conv.input) > 2 else np.zeros(weight.shape[0])
            g.bypass(add, source)
            inputs[0] = source
            inputs[2:] = [g.constant(bias + weight.sum(axis=(1, 2, 3)) * shift, conv.input[1])]
        del conv.input[:]
        conv.input.extend(inputs)
        g.index()


def fold_pixels(g):
    """det.onnx: resized RGBA bytes go straight to the first convolution."""
    first = next(n for n in g.graph.node if n.op_type == "Conv")
    if g.values[first.input[1]].shape[1] == 4:
        return
    chain = {n.op_type: n for n in g.graph.node[: list(g.graph.node).index(first)]}
    scale = g.values[next(i for i in chain["Mul"].input if i in g.values)].astype(np.float64)
    mean = g.values[next(i for i in chain["Add"].input if i in g.values)].astype(np.float64)
    order = g.values[chain["Gather"].input[1]]
    weight = g.values[first.input[1]].astype(np.float64)
    planes = np.zeros((weight.shape[0], 4, *weight.shape[2:]))
    for i, channel in enumerate(order):
        planes[:, channel] = weight[:, i] * scale[i]
        planes[:, 3] += weight[:, i] * mean[i] / 255
    for op in ("Cast", "Gather", "Mul", "Add", "Transpose"):
        g.graph.node.remove(chain[op])
    at = list(g.graph.node).index(first)
    g.graph.node.insert(at, helper.make_node("Transpose", ["det_resized"], ["det_planes"], perm=[0, 3, 1, 2]))
    g.graph.node.insert(at + 1, helper.make_node("Cast", ["det_planes"], [first.input[0]], to=TensorProto.FLOAT))
    first.input[1] = g.constant(planes, "pixels")
    g.index()


for name in ("det.onnx", "rec.onnx"):
    model = onnx.load(DIR / name)
    before = len(model.graph.node)
    g = Graph(model)
    fold_constants(g)
    fold_after(g)
    fold_before(g)
    if name == "det.onnx":
        fold_pixels(g)
    g.save(model, DIR / name)
    print(f"{name}: {before} nodes to {len(model.graph.node)}")
