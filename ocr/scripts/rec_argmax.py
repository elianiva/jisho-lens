"""Make the PP-OCRv5 recognizer return one class per step instead of probabilities.

The converted model ends in Softmax over 18,385 classes. The app decodes CTC from the
best class at each step only, so this replaces that Softmax with ArgMax on the same
axis. Softmax keeps the order of its inputs, so the labels do not change, and the
output shrinks from steps x 18,385 floats to steps int64 labels.

    uv run --with onnx python ocr/scripts/rec_argmax.py apps/android/src/main/assets/ocr/rec.onnx
"""

import sys

import onnx
from onnx import TensorProto, helper

path = sys.argv[1]
model = onnx.load(path)
graph = model.graph
last = graph.node[-1]
if last.op_type == "ArgMax":
    sys.exit(f"{path} already ends in ArgMax")
assert last.op_type == "Softmax" and last.output[0] == graph.output[0].name, last

output = graph.output[0].name
graph.node.remove(last)
graph.node.append(helper.make_node("ArgMax", [last.input[0]], [output], axis=2, keepdims=0))
batch, steps = graph.output[0].type.tensor_type.shape.dim[:2]
graph.output.remove(graph.output[0])
graph.output.append(helper.make_tensor_value_info(output, TensorProto.INT64, [batch.dim_param, steps.dim_param]))
onnx.checker.check_model(model)
onnx.save(model, path)
