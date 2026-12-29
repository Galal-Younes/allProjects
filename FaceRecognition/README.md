# Face Recognition Desktop Studio

A local Python 3.11 desktop application for demonstrating consent-based face
recognition. The application compares faces only against profiles enrolled by
the operator. It does not search external identity databases, stream images to
a server, or store raw facial photographs.

## Features

- Dashboard with live profile, sample and session counts, shortcuts and recent activity
- Enrollment from a local image or webcam, with explicit consent and multiple
  samples per profile
- Numbered face selection when an enrollment image contains multiple faces
- Live webcam and still-image recognition of multiple faces
- Unknown and ambiguous-match rejection with similarity scores
- Searchable profiles, details, additional samples and confirmed deletion
- Configurable thresholds, minimum face size, camera index and dark/light themes
- Desktop evaluation dashboard with threshold charts and an acceptance matrix
- SQLite persistence, automated tests and a labeled-dataset evaluation tool

This is an academic demonstration. Use it only with people who have agreed to
the specific collection and recognition. Obtain permission before processing
an image containing other people. The application cannot verify consent or
prevent an operator from selecting the wrong person.

## How the AI pipeline works

1. OpenCV captures webcam frames. Pillow loads local images and handles EXIF
   orientation. The engine receives BGR arrays.
2. The pretrained InsightFace detector finds face boxes and five landmarks.
3. InsightFace uses those landmarks to align the selected face before its
   pretrained recognition model extracts a 512-value embedding.
4. The application normalizes each embedding to unit length.
5. For each enrolled profile, the application averages its normalized samples
   and normalizes that average. It compares the query with each profile
   centroid using cosine similarity.
6. A match requires the best score to meet the configured threshold. When
   there is a second profile, the best score must also lead it by the
   configured ambiguity margin. Otherwise the result is Unknown Person.
   Faces below the minimum size are rejected before encoding. Very dark,
   very bright or low-detail crops are also rejected using simple brightness
   and Laplacian-variance checks. These heuristics can reject good images or
   miss poor ones and are not calibrated quality measurements.

Face detection answers “where is a face?” Face recognition compares the
representation of a detected face with representations of enrolled people.
An embedding is a numerical feature vector, not a photograph. It is still
sensitive biometric data.

For vectors a and b, cosine similarity is (a · b) / (||a|| ||b||). For
normalized vectors this is their dot product. Scores range from −1 to 1.
A score is not a probability or a guarantee of identity. The initial threshold
of 0.45 and margin of 0.05 are starting settings, not validated operating
points. Raising the threshold usually reduces false acceptance while
increasing rejection. Evaluate settings on representative, consented data.

**Pretrained components** are the InsightFace detector and recognition
network, executed by ONNX Runtime. They were not trained from scratch here.
**Project components** include the local adapters, normalization and matching,
consent workflow, database, interface, camera handling, logging, tests and
evaluation metrics.

## Technology

Python 3.11, Tkinter, Pillow, OpenCV, NumPy, InsightFace, ONNX Runtime CPU and
SQLite. The graphical interface uses Tkinter, so OpenCV does not need a
separate display window.

## Linux installation

Install Python 3.11 with its Tkinter support and a C/C++ compiler. Package
names vary by distribution. On Debian-based distributions that provide these
packages, the system packages are typically `python3.11`, `python3.11-venv`,
`python3.11-tk` and `build-essential`. InsightFace 0.7.3 may compile an
extension during installation.

From the `FaceRecognition` folder run

```bash
python3.11 -m venv .venv
source .venv/bin/activate
python -m pip install --upgrade pip setuptools wheel
python -m pip install numpy==1.26.4 'Cython<3.1'
python -m pip install --no-build-isolation -r requirements.txt
```

The preliminary NumPy and Cython installation supplies build dependencies for
InsightFace. If a compiler is unavailable, install the distribution's
development tools. Use a fresh environment if OpenCV or NumPy versions
conflict. The project uses the headless OpenCV wheel because Tkinter provides
the interface and InsightFace's image augmentation dependency also uses it.

## Models

See [models/README.md](models/README.md) for the official model download,
licensing terms and exact directory layout. The application requires
`models/buffalo_l/det_10g.onnx` and `models/buffalo_l/w600k_r50.onnx`.
It checks these files before loading the model and never downloads them
automatically. With the packages and files installed, normal operation is
offline. The model adapter disables Albumentations update checks and
ONNX Runtime telemetry before loading inference sessions.

## PyCharm

1. Open the `FaceRecognition` directory as a project.
2. In Settings → Project → Python Interpreter, select the existing
   `.venv/bin/python` interpreter or create a Python 3.11 virtual environment
   and install the dependencies above.
3. Create a Python run configuration for `main.py` with the project directory
   as its working directory.
4. Run the configuration. The local data and model paths are resolved from
   the source location.

From a terminal, launch with

```bash
python main.py
```

Use `python main.py --check` to check package and model presence. This check
does not run inference or test the camera.

## Registering a person

1. Obtain informed consent to store and use face embeddings.
2. Open **Register Person** and enter the person's full name.
3. Choose an image or start the camera and capture a frame.
4. If multiple faces appear, click the intended person's numbered box.
5. Add the selected sample. Repeat with different angles or lighting if useful.
6. Confirm consent before adding samples, then save. Only selected embeddings are stored.

To add samples later, select the profile in **People Database** and choose
**Add samples**. Verify consent again. A single image with multiple faces
requires an explicit selection. No face or a face below the configured size
cannot be enrolled.

## Recognition

Open **Image Recognition** and choose a local image, or open **Live
Recognition** and start the camera. Each numbered box corresponds to the
result shown below the preview. A score appears when a comparison was
possible. Unknown results include insufficient similarity, ambiguity or a
face that fails the size or quality checks. Stop the camera when finished. Live activity is logged
at most once every five seconds while faces are present. Still-image
recognition logs each detected face once.

Use **Settings** to change matching and detection thresholds, the
minimum face size, camera index or theme. A larger detection threshold can
miss faces. Minimum face size is measured in source-image pixels.

## Database and deletion

The SQLite file is created at `data/faces.sqlite3`.

- `persons` stores an ID, name and creation time.
- `face_embeddings` stores the profile ID, normalized float32 vector, model
  identifier and creation time.
- `recognition_logs` stores the nullable profile ID, result, similarity score
  and timestamp. The most recent 100 entries are retained.

The interface also records recognition session starts in `workspace_sessions`.
An image session is counted after processing succeeds. A live session is counted
when the first camera frame is displayed. Session tracking begins with the
redesigned interface, so older per-face logs are not converted into sessions.
Settings can clear activity and session history without deleting profiles.

Deleting a profile asks for confirmation and cascades to its embeddings and
associated matched logs. SQLite secure deletion is enabled for application
connections. This does not guarantee erasure from filesystem snapshots,
backups, storage wear-leveling or copies made elsewhere. Unknown logs contain
no face image or profile ID. Restrict access to the data directory and use
appropriate encrypted storage and backup controls. No raw images are saved
by the application.

## Testing

Run from the project directory

```bash
python -m unittest discover -s tests -v
```

The tests use synthetic numerical vectors to test application logic, including
serialization, deletion, consent, matching and rejection. These are unit
tests and do not measure recognition accuracy.

With the model files installed, run the opt-in inference smoke test

```bash
FACE_MODEL_TESTS=1 python -m unittest tests.test_model_integration -v
```

To also test actual embedding extraction, set `FACE_CONSENTED_IMAGE` to an
image path whose subjects have consented to processing. The test requires
at least one sufficiently large detectable face. The smoke test also runs
the encoder on synthetic texture to check alignment and inference wiring.
This does not validate recognition accuracy.

With a graphical display available, run the optional desktop smoke test

```bash
FACE_UI_TESTS=1 python -m unittest tests.test_ui_smoke tests.test_desktop_workflows -v
```

For a real evaluation, use an authorized dataset with separate enrollment and
test images. Create a CSV with columns `path,person_id,split`. Paths are
relative to the CSV directory. Each image must contain exactly one sufficiently
large, well-lit, sharp face. Use `enroll` for gallery images, `test` for new images of enrolled
people, and `unknown` for held-out identities. Give each person a consistent
pseudonymous ID. Example file layout

```csv
path,person_id,split
enrollment/a1.jpg,subject_a,enroll
test/a2.jpg,subject_a,test
held_out/b1.jpg,subject_b,unknown
```

Run

```bash
python -m evaluation.evaluate_model /path/to/manifest.csv --thresholds 0.35 0.45 0.55 --margin 0.05
```

The same manifest can be selected in the desktop **Evaluation** page.
Confirm consent, enter comma-separated thresholds, and run the evaluation.
The page displays FAR, FRR, misidentification, a rate chart and an acceptance
matrix. Choose a threshold to apply it to recognition. Results remain in
memory for the current workspace session. Cancelling stops after the current
image has been processed.

The command-line tool prints JSON with counts and rates for each threshold. False acceptance
is the fraction of unknown probes accepted as any enrolled person. False
rejection is the fraction of genuine probes rejected. Misidentification is
the fraction of genuine probes assigned the wrong enrolled identity. The
false-negative identification rate combines rejection and misidentification.
The tool rejects duplicate paths and identities shared between enrollment
and unknown splits. It does not modify the application database.

Use a separate validation set to choose settings and a held-out test set to
report performance. Include different lighting, poses, cameras and people.
Report sample counts and conditions alongside any rates. No accuracy figure
is assumed or supplied.

## Limitations and privacy

Recognition can be affected by lighting, pose, occlusion, camera quality,
demographic differences and the number of enrolled profiles. The system does
not perform liveness detection and can be fooled by photographs. It is not
suitable for access control, surveillance or consequential decisions. Obtain
consent, minimize retention and delete profiles when no longer needed.
Embeddings and logs remain sensitive even without stored photographs.

InsightFace model terms may restrict use to non-commercial research. Review
the [official model terms](https://github.com/deepinsight/insightface) before
using the pretrained weights.

## Project layout

- `core/` contains detection, encoding, matching and image adapters.
- `database/` contains the schema and SQLite operations.
- `modules/` contains registration, recognition, profile and camera services.
- `ui/` contains the desktop pages and shared widgets.
- `evaluation/` contains the manifest-based evaluation tool and metrics.
- `tests/` contains automated unit tests.
- `models/` and `data/` hold local model and application data files.


## Interface previews

Screenshots show the interface with an isolated, empty local database.

- [Dashboard](docs/screenshots/dashboard.png)
- [Registration](docs/screenshots/register_person.png)
- [Live recognition](docs/screenshots/live_recognition.png)
- [Image recognition](docs/screenshots/image_recognition.png)
- [People database](docs/screenshots/people_database.png)
- [Evaluation](docs/screenshots/evaluation.png)
- [Settings](docs/screenshots/settings.png)

Standard Tkinter does not provide native operating-system file drag-and-drop
in this application. Use **Browse image** to select a file.
