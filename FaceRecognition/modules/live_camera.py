"""Background camera capture with a bounded latest-frame queue."""
import queue
import threading
import time


class CameraStream:
    # A camera can only be owned by one view at a time.
    _camera_lock = threading.Lock()

    def __init__(self, index: int, process=None):
        self.index = index
        self.process = process
        self.events = queue.Queue(maxsize=1)
        self.stop_event = threading.Event()
        self.thread = None

    def _publish(self, event):
        try:
            self.events.get_nowait()
        except queue.Empty:
            pass
        try:
            self.events.put_nowait(event)
        except queue.Full:
            pass

    def start(self):
        if self.thread and self.thread.is_alive():
            return
        self.stop_event.clear()
        self.thread = threading.Thread(target=self._run, daemon=True)
        self.thread.start()

    def stop(self):
        self.stop_event.set()

    def _run(self):
        if not self._camera_lock.acquire(blocking=False):
            self._publish(("error", "Camera is still in use. Try again shortly."))
            return
        camera = None
        try:
            import cv2
            camera = cv2.VideoCapture(self.index)
            if not camera.isOpened():
                raise RuntimeError("Camera unavailable. Check the camera index and permissions.")
            while not self.stop_event.is_set():
                ok, frame = camera.read()
                if not ok:
                    raise RuntimeError("Could not read a camera frame.")
                value = self.process(frame) if self.process else frame
                self._publish(("frame", value))
                self.stop_event.wait(0.03)
        except Exception as exc:
            self._publish(("error", str(exc)))
        finally:
            if camera is not None:
                camera.release()
            self._camera_lock.release()
