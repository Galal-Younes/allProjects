import importlib.util
import unittest
from unittest.mock import Mock, patch
import numpy as np
from core.face_detector import FaceDetector
from modules.live_camera import CameraStream


class DetectorTests(unittest.TestCase):
    def test_multiple_boxes_and_empty_output(self):
        model = Mock()
        detector = FaceDetector(model)
        frame = np.zeros((100, 100, 3), dtype=np.uint8)
        model.detect.return_value = (np.array([[-2, 4, 40, 50, .9], [50, 10, 110, 80, .8]]),
                                     np.zeros((2, 5, 2), dtype=np.float32))
        faces = detector.detect(frame)
        self.assertEqual(len(faces), 2)
        self.assertEqual(faces[0].box, (0, 4, 40, 50))
        self.assertEqual(faces[1].box, (50, 10, 100, 80))
        model.detect.return_value = (np.empty((0, 5)), None)
        self.assertEqual(detector.detect(frame), [])


@unittest.skipUnless(importlib.util.find_spec("cv2"), "OpenCV required")
class CameraTests(unittest.TestCase):
    def test_unavailable_camera_reports_error_and_releases(self):
        camera = Mock()
        camera.isOpened.return_value = False
        with patch("cv2.VideoCapture", return_value=camera):
            stream = CameraStream(999)
            stream.start()
            kind, message = stream.events.get(timeout=5)
            stream.thread.join(timeout=5)
        self.assertEqual(kind, "error")
        self.assertIn("unavailable", message)
        camera.release.assert_called_once()

    def test_stop_releases_camera(self):
        camera = Mock()
        camera.isOpened.return_value = True
        camera.read.return_value = (True, np.zeros((10, 10, 3), dtype=np.uint8))
        with patch("cv2.VideoCapture", return_value=camera):
            stream = CameraStream(0)
            stream.start()
            kind, frame = stream.events.get(timeout=5)
            stream.stop()
            stream.thread.join(timeout=5)
        self.assertEqual(kind, "frame")
        self.assertFalse(stream.thread.is_alive())
        camera.release.assert_called_once()
