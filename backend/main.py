import os, tempfile, json
from pathlib import Path
from collections import Counter
from fastapi import FastAPI, UploadFile, File, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from PIL import Image

app = FastAPI(title="Ürün Sayım AI API", version="1.0.0")
app.add_middleware(CORSMiddleware, allow_origins=["*"], allow_methods=["*"], allow_headers=["*"])
MODEL_NAME = os.getenv("YOLO_WORLD_MODEL", "yolov8s-worldv2.pt")
CLASSES = ["bottle", "box", "can", "package", "jar", "bag"]
_model = None
_reader = None

def get_model():
    global _model
    if _model is None:
        from ultralytics import YOLOWorld
        _model = YOLOWorld(MODEL_NAME)
        _model.set_classes(CLASSES)
    return _model

def run_detection(path: str):
    model = get_model()
    try:
        from sahi import AutoDetectionModel
        from sahi.predict import get_sliced_prediction
        detection_model = AutoDetectionModel.from_pretrained(
            model_type="ultralytics", model_path=MODEL_NAME, confidence_threshold=0.30,
            device="cuda:0" if __import__('torch').cuda.is_available() else "cpu")
        if hasattr(detection_model.model, "set_classes"):
            detection_model.model.set_classes(CLASSES)
        sliced = get_sliced_prediction(path, detection_model, slice_height=640, slice_width=640,
            overlap_height_ratio=0.25, overlap_width_ratio=0.25, verbose=0)
        labels = [p.category.name for p in sliced.object_prediction_list]
        return labels, "YOLO-World + SAHI"
    except Exception:
        result = model.predict(path, conf=0.30, iou=0.45, verbose=False)[0]
        labels = [result.names[int(c)] for c in result.boxes.cls.tolist()] if result.boxes is not None else []
        return labels, "YOLO-World (tam kare yedek)"

def run_gemini_fallback(path: str):
    key = os.getenv("GEMINI_API_KEY", "")
    if not key: return None
    from google import genai
    from google.genai import types
    client = genai.Client(api_key=key)
    with Image.open(path) as im:
        response = client.models.generate_content(
            model=os.getenv("GEMINI_MODEL", "gemini-2.5-flash"),
            contents=["Bu raf/depo fotoğrafındaki görünür ambalajları say. Yalnızca JSON: {\"counts\":{\"bottle\":0,\"box\":0,\"can\":0,\"package\":0,\"jar\":0,\"bag\":0}}. Emin olmadığın nesneleri sayma.", im],
            config=types.GenerateContentConfig(response_mime_type="application/json"))
    payload = json.loads(response.text or "{}")
    return {str(k): int(v) for k, v in payload.get("counts", {}).items() if str(k) in CLASSES and int(v) >= 0}

def run_ocr(path: str):
    global _reader
    if _reader is None:
        import easyocr
        _reader = easyocr.Reader(["tr", "en"], gpu=False)
    return [text for _, text, score in _reader.readtext(path) if score * 100 >= 60]

@app.get("/health")
def health(): return {"status": "ok", "model": MODEL_NAME, "classes": CLASSES}

@app.post("/scan")
async def scan(image: UploadFile = File(...)):
    if image.content_type not in {"image/jpeg", "image/png", "image/webp", "image/bmp"}:
        raise HTTPException(415, "JPG, PNG, WEBP veya BMP yükleyin")
    suffix = Path(image.filename or "photo.jpg").suffix or ".jpg"
    with tempfile.NamedTemporaryFile(delete=False, suffix=suffix) as f:
        f.write(await image.read()); path = f.name
    try:
        with Image.open(path) as im: im.verify()
        labels, engine = run_detection(path)
        ocr = run_ocr(path)
        counts = dict(Counter(labels))
        if not counts and os.getenv("GEMINI_API_KEY"):
            fallback = run_gemini_fallback(path)
            if fallback is not None:
                counts = fallback
                engine += " + Gemini 2.5 Flash yedek"
        return {"total": sum(counts.values()), "counts": counts, "ocr_text": ocr, "engine": engine}
    except Exception as e:
        raise HTTPException(500, f"Görüntü analizi başarısız: {e}")
    finally:
        Path(path).unlink(missing_ok=True)
