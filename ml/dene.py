"""Eğitilen modele elle talep yazıp tahminini görmek için.

Kullanım: python dene.py [--model KLASOR]
Her satıra   konu | mesaj   yaz; konu istemiyorsan yalnız mesajı yaz. Çıkmak için boş satır.
"""
import argparse
import json
import sys
from pathlib import Path

import torch
from transformers import AutoTokenizer, BertForSequenceClassification

VARSAYILAN_MODEL = Path(__file__).resolve().parent / "models" / "destek-siniflandirici-v2"
GUVEN_ESIGI = 0.6


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", type=Path, default=VARSAYILAN_MODEL)
    args = ap.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stdin.reconfigure(encoding="utf-8")

    sicaklik = json.loads((args.model / "kalibrasyon.json").read_text(encoding="utf-8"))["sicaklik"]
    tokenizer = AutoTokenizer.from_pretrained(args.model, local_files_only=True)
    model = BertForSequenceClassification.from_pretrained(args.model, local_files_only=True).eval()

    print("Talep yaz (konu | mesaj). Çıkmak için boş satır.")
    for satir in sys.stdin:
        satir = satir.strip()
        if not satir:
            break
        konu, _, mesaj = satir.partition("|")
        if not mesaj:
            konu, mesaj = "", konu
        girdi = tokenizer(konu.strip(), mesaj.strip(), truncation=True, max_length=128, return_tensors="pt")
        with torch.no_grad():
            p = torch.softmax(model(**girdi).logits[0] / sicaklik, dim=-1)
        guven, sira = p.topk(3)
        print("  " + "  ".join(f"{model.config.id2label[int(i)]} %{float(g) * 100:.0f}"
                               for g, i in zip(guven, sira)))
        if float(guven[0]) < GUVEN_ESIGI:
            print("  (güven düşük: arayüzde öneri yapılmaz)")


if __name__ == "__main__":
    main()
