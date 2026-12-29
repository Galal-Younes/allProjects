"""Still-image recognition service."""
from core.image_processor import load_image
from modules.recognition import Recognition


class ImageRecognition:
    def __init__(self, engine, recognition: Recognition):
        self.engine = engine
        self.recognition = recognition

    def run(self, path: str):
        image = load_image(path)
        gallery, names = self.recognition.gallery()
        results = self.recognition.compare(self.engine.analyze(image), gallery, names)
        self.recognition.log_results(results)
        return image, results
