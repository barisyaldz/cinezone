"""BERTurk ön eğitimli modelini ml/models/berturk-base klasörüne indirir."""
from pathlib import Path

from transformers import AutoModel, AutoTokenizer

MODEL_NAME = "dbmdz/bert-base-turkish-cased"
OUT_DIR = Path(__file__).resolve().parent / "models" / "berturk-base"

print("Tokenizer indiriliyor...")
tokenizer = AutoTokenizer.from_pretrained(MODEL_NAME)
print("Model indiriliyor...")
model = AutoModel.from_pretrained(MODEL_NAME)

model.save_pretrained(OUT_DIR)
tokenizer.save_pretrained(OUT_DIR)
print(f"Model kaydedildi: {OUT_DIR}")
