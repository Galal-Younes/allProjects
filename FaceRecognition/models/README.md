# Model setup

This project uses the InsightFace **buffalo_l** pretrained model pack on CPU.
Download the pack from the official
[InsightFace model releases](https://github.com/deepinsight/insightface/releases/tag/v0.7).
Review the model terms first. InsightFace's code is MIT licensed, while its
provided pretrained models are for non-commercial research purposes. Confirm
that your intended academic use is permitted.

Extract the archive so these files exist:

    FaceRecognition/
      models/
        buffalo_l/
          det_10g.onnx
          w600k_r50.onnx

Other files from the pack are unnecessary for this application. Keeping only
these two avoids loading unrelated models. Do not rename the files. The app
checks for local files before initializing InsightFace and does not download
models on startup. Once dependencies and models are installed, inference works
offline. Never commit model files or biometric data to a public repository.

A replacement model needs a compatible detector/encoder adapter, embedding
dimension and a new model identifier in the database. Do not compare embeddings
from different models. Existing profiles must be re-enrolled if the model changes.
