"""Launch the local desktop application."""
import argparse
import sys


def main() -> int:
    parser = argparse.ArgumentParser(description="Local face recognition desktop application")
    parser.add_argument("--check", action="store_true", help="Check dependencies and local model files without opening the UI")
    args = parser.parse_args()
    if args.check:
        import importlib.util
        from config import MODEL_DIR
        modules = ("numpy", "cv2", "PIL", "tkinter", "onnxruntime", "insightface")
        missing = [name for name in modules if importlib.util.find_spec(name) is None]
        missing += [str(MODEL_DIR / name) for name in ("det_10g.onnx", "w600k_r50.onnx")
                    if not (MODEL_DIR / name).is_file()]
        if missing:
            print("Missing requirements:\n" + "\n".join(missing))
            return 1
        print("Dependencies and model files are present. Run the app to verify model inference.")
        return 0
    try:
        import tkinter as tk
        from tkinter import messagebox
        from ui.app import Application
        root = tk.Tk()
        try:
            Application(root)
        except Exception as exc:
            messagebox.showerror("Startup failed", str(exc), parent=root)
            root.destroy()
            return 1
        root.mainloop()
        return 0
    except (ImportError, OSError, RuntimeError) as exc:
        print(f"Unable to start the desktop application: {exc}", file=sys.stderr)
        return 1
    except Exception as exc:
        print(f"Desktop startup failed: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
