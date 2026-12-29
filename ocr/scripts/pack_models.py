"""Turn the PP-OCRv5 assets into the models the app runs. Run once, after rec_argmax.py:

    uv run --with onnx --with numpy python ocr/scripts/pack_models.py apps/android/src/main/assets/ocr

- det.onnx takes the page as RGBA bytes [1, H, W, 4] and a target size [h, w]. The graph
  resizes it, swaps it to BGR, normalizes it, and runs the detector, so no pixel loop
  runs on the JVM.
- line.onnx is new. It cuts one line out of the same page bytes, resizes it to the
  recognizer's height, turns a vertical line a quarter turn counterclockwise, normalizes
  it, and pads it to the batch width.
- rec.onnx keeps only the classes Japanese text uses: every non-ideograph, and the kanji of
  JIS X 0208 with the three joyo forms it lacks. dict.txt shrinks to match.
"""

import sys
from pathlib import Path

import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper, version_converter

OPSET = 17
DIR = Path(sys.argv[1])


def const(name, value):
    return helper.make_node("Constant", [], [name], value=numpy_helper.from_array(np.asarray(value), name))


def resize(src, sizes, out):
    # half_pixel and no antialias, as OpenCV's INTER_LINEAR that PaddleOCR uses.
    return helper.make_node("Resize", [src, "", "", sizes], [out], mode="linear", coordinate_transformation_mode="half_pixel")


def pack_det():
    path = DIR / "det.onnx"
    model = onnx.load(path)
    if model.graph.input[0].name == "image":
        return print("det.onnx already takes page bytes")
    model = version_converter.convert_version(model, OPSET)
    graph = model.graph
    old = graph.input[0]
    graph.input.remove(old)
    std = np.array([0.229, 0.224, 0.225], np.float32)  # applied to B, G, R in that order
    mean = np.array([0.485, 0.456, 0.406], np.float32)
    nodes = [
        const("det_one", np.array([1], np.int64)),
        const("det_four", np.array([4], np.int64)),
        helper.make_node("Concat", ["det_one", "size", "det_four"], ["det_sizes"], axis=0),
        resize("image", "det_sizes", "det_resized"),
        helper.make_node("Cast", ["det_resized"], ["det_float"], to=TensorProto.FLOAT),
        const("det_bgr_index", np.array([2, 1, 0], np.int64)),
        helper.make_node("Gather", ["det_float", "det_bgr_index"], ["det_bgr"], axis=3),
        const("det_scale", 1 / (255 * std)),
        const("det_bias", -mean / std),
        helper.make_node("Mul", ["det_bgr", "det_scale"], ["det_scaled"]),
        helper.make_node("Add", ["det_scaled", "det_bias"], ["det_normal"]),
        helper.make_node("Transpose", ["det_normal"], [old.name], perm=[0, 3, 1, 2]),
    ]
    for node in reversed(nodes):
        graph.node.insert(0, node)
    graph.input.insert(0, helper.make_tensor_value_info("image", TensorProto.UINT8, [1, "H", "W", 4]))
    graph.input.insert(1, helper.make_tensor_value_info("size", TensorProto.INT64, [2]))
    onnx.checker.check_model(model)
    onnx.save(model, path)


def make_line():
    reverse = helper.make_graph(
        [
            helper.make_node("Transpose", ["float"], ["turned"], perm=[0, 3, 2, 1]),
            const("rs", np.array([-1], np.int64)),
            const("re", np.array([np.iinfo(np.int64).min], np.int64)),
            const("ra", np.array([2], np.int64)),
            helper.make_node("Slice", ["turned", "rs", "re", "ra", "rs"], ["upright"]),
        ],
        "vertical",
        [],
        [helper.make_tensor_value_info("upright", TensorProto.FLOAT, None)],
    )
    straight = helper.make_graph(
        [helper.make_node("Transpose", ["float"], ["upright"], perm=[0, 3, 1, 2])],
        "horizontal",
        [],
        [helper.make_tensor_value_info("upright", TensorProto.FLOAT, None)],
    )
    nodes = [
        const("axes", np.array([1, 2], np.int64)),
        helper.make_node("Slice", ["image", "starts", "ends", "axes"], ["crop"]),
        const("one", np.array([1], np.int64)),
        const("four", np.array([4], np.int64)),
        helper.make_node("Concat", ["one", "size", "four"], ["sizes"], axis=0),
        resize("crop", "sizes", "resized"),
        helper.make_node("Cast", ["resized"], ["float"], to=TensorProto.FLOAT),
        helper.make_node("If", ["vertical"], ["upright"], then_branch=reverse, else_branch=straight),
        # After the transpose, where a channel is one block to copy instead of every fourth number.
        const("bgr_index", np.array([2, 1, 0], np.int64)),
        helper.make_node("Gather", ["upright", "bgr_index"], ["bgr"], axis=1),
        const("scale", np.array(1 / 127.5, np.float32)),
        const("minus_one", np.array(-1, np.float32)),
        helper.make_node("Mul", ["bgr", "scale"], ["scaled"]),
        helper.make_node("Add", ["scaled", "minus_one"], ["normal"]),
        helper.make_node("Pad", ["normal", "pads"], ["line"], mode="constant"),
    ]
    graph = helper.make_graph(
        nodes,
        "line",
        [
            helper.make_tensor_value_info("image", TensorProto.UINT8, [1, "H", "W", 4]),
            helper.make_tensor_value_info("starts", TensorProto.INT64, [2]),
            helper.make_tensor_value_info("ends", TensorProto.INT64, [2]),
            helper.make_tensor_value_info("size", TensorProto.INT64, [2]),
            helper.make_tensor_value_info("vertical", TensorProto.BOOL, []),
            helper.make_tensor_value_info("pads", TensorProto.INT64, [8]),
        ],
        [helper.make_tensor_value_info("line", TensorProto.FLOAT, [1, 3, 48, "width"])],
    )
    model = helper.make_model(graph, opset_imports=[helper.make_opsetid("", OPSET)])
    model.ir_version = 8
    onnx.checker.check_model(model)
    onnx.save(model, DIR / "line.onnx")


def japanese(label):
    if len(label) != 1:
        return True
    o = ord(label)
    ideograph = 0x3400 <= o <= 0x4DBF or 0x4E00 <= o <= 0x9FFF or 0xF900 <= o <= 0xFAFF or o >= 0x20000
    if not ideograph:
        return True
    if label in "塡剝頰":
        return True
    try:
        label.encode("cp932")
        return True
    except UnicodeEncodeError:
        return False


def prune_rec():
    path = DIR / "rec.onnx"
    labels = (DIR / "dict.txt").read_text(encoding="utf-8").split("\n")
    if labels[-1] == "":
        labels.pop()
    model = onnx.load(path)
    graph = model.graph
    weight = next((n for n in graph.node if n.op_type == "Constant" and n.output[0] == "linear_8.w_0"), None)
    if weight is None:
        return print("rec.onnx is already fused")
    bias = next(n for n in graph.node if n.op_type == "Constant" and n.output[0] == "linear_8.b_0")
    w = numpy_helper.to_array(weight.attribute[0].t)
    b = numpy_helper.to_array(bias.attribute[0].t)
    if w.shape[1] != len(labels) + 2:
        return print(f"rec.onnx has {w.shape[1]} classes for {len(labels)} labels; already pruned?")
    # Class 0 is the CTC blank and the last class is the space after the dictionary.
    keep = [0] + [i + 1 for i, label in enumerate(labels) if japanese(label)] + [len(labels) + 1]
    weight.attribute[0].t.CopyFrom(numpy_helper.from_array(np.ascontiguousarray(w[:, keep]), "linear_8.w_0"))
    bias.attribute[0].t.CopyFrom(numpy_helper.from_array(np.ascontiguousarray(b[keep]), "linear_8.b_0"))
    model = version_converter.convert_version(model, OPSET)
    onnx.checker.check_model(model)
    onnx.save(model, path)
    kept = [labels[i - 1] for i in keep[1:-1]]
    (DIR / "dict.txt").write_text("\n".join(kept) + "\n", encoding="utf-8")
    print(f"rec.onnx keeps {len(kept)} of {len(labels)} labels")


pack_det()
make_line()
prune_rec()
