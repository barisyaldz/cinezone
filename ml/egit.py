"""Destek talebi sınıflandırıcısı: BERTurk'e kapsamlı ince ayar (fine-tuning).

Birkaç eğitim ayarını dener, en iyi ayar+epoch'u YALNIZCA val skoruyla seçer
(makro F1, eşitlikte düşük val kaybı). Test setlerine hiç bakmaz; onları
degerlendir.py ölçer. Böylece test skoru seçim yüzünden iyimser çıkmaz.

Girdi : ml/models/berturk-base, ml/data/destek/{train,val}.jsonl
Çıktı : ml/models/destek-siniflandirici-v2/
          model + tokenizer, kalibrasyon.json (sıcaklık), egitim_raporu.txt
        En iyi model her iyileşmede diske yazılır; eğitim yarıda kesilse de kalır.

Kullanım:
  python egit.py                         tam eğitim
  python egit.py --deneme --cikti KLASOR küçük veriyle uçtan uca kontrol
"""
import argparse
import json
import random
import sys
import time
from pathlib import Path

import numpy as np
import torch
import torch.nn.functional as F
from sklearn.metrics import accuracy_score, f1_score
from torch.utils.data import DataLoader
from transformers import (
    AutoTokenizer,
    BertForSequenceClassification,
    get_linear_schedule_with_warmup,
)

ML = Path(__file__).resolve().parent
TABAN = ML / "models" / "berturk-base"
VERI = ML / "data" / "destek"
CIKTI = ML / "models" / "destek-siniflandirici-v2"

# SupportCategory enum'uyla aynı sıra ve adlar
ETIKETLER = ["PAYMENT", "ACCOUNT", "BAN_APPEAL", "CONTENT", "TECHNICAL", "COMMUNITY", "SUGGESTION", "OTHER"]
E2I = {e: i for i, e in enumerate(ETIKETLER)}

MAKS_TOKEN = 128
BATCH = 16
EPOCH = 8
SABIR = 3                # val makro F1 bu kadar epoch iyileşmezse ayar erken biter
AGIRLIK_ZAYIFLAMASI = 0.01
ISINMA_ORANI = 0.1
TOHUM = 42

# hiz: en üst katmanların öğrenme hızı
# yumusatma: label smoothing; modelin aşırı emin olmasını azaltır (%95 güvenle yanlış)
# katman_azalma: alt katmanlara doğru hız bu oranla düşer; önceden öğrenilmiş dil bilgisi korunur
AYARLAR = [
    {"ad": "A_temel", "hiz": 2e-5, "yumusatma": 0.0, "katman_azalma": 1.0},
    {"ad": "B_yumusatma", "hiz": 3e-5, "yumusatma": 0.1, "katman_azalma": 1.0},
    {"ad": "C_katmanli", "hiz": 5e-5, "yumusatma": 0.1, "katman_azalma": 0.9},
]


def oku(ad):
    with open(VERI / ad, encoding="utf-8") as f:
        return [json.loads(satir) for satir in f if satir.strip()]


def yukleyici(kayitlar, tokenizer, karistir):
    def topla(parti):
        girdi = tokenizer(
            [k["konu"] for k in parti],
            [k["mesaj"] for k in parti],
            truncation=True,
            max_length=MAKS_TOKEN,
            padding=True,
            return_tensors="pt",
        )
        return girdi, torch.tensor([E2I[k["etiket"]] for k in parti])

    return DataLoader(kayitlar, batch_size=BATCH, shuffle=karistir, collate_fn=topla)


def parametre_gruplari(model, ayar):
    """Katman başına öğrenme hızı; bias ve LayerNorm'a weight decay uygulanmaz."""
    katman_sayisi = model.config.num_hidden_layers

    def derinlik(ad):
        if ad.startswith("bert.embeddings"):
            return katman_sayisi + 1
        if ad.startswith("bert.encoder.layer."):
            return katman_sayisi - int(ad.split(".")[3])
        return 0  # pooler ve sınıflandırıcı

    gruplar = {}
    for ad, p in model.named_parameters():
        muaf = ad.endswith(("bias", "LayerNorm.weight"))
        d = derinlik(ad)
        grup = gruplar.setdefault((d, muaf), {
            "params": [],
            "lr": ayar["hiz"] * ayar["katman_azalma"] ** d,
            "weight_decay": 0.0 if muaf else AGIRLIK_ZAYIFLAMASI,
        })
        grup["params"].append(p)
    return list(gruplar.values())


@torch.no_grad()
def logitler(model, kayitlar, tokenizer):
    model.eval()
    z, y = [], []
    for girdi, etiket in yukleyici(kayitlar, tokenizer, karistir=False):
        z.append(model(**girdi).logits)
        y.append(etiket)
    return torch.cat(z), torch.cat(y)


def sicaklik_bul(z, y):
    """Val kaybını en aza indiren sıcaklık: güven değerleri gerçek doğruluğa yaklaşır."""
    adaylar = np.arange(0.5, 5.01, 0.05)
    kayiplar = [F.cross_entropy(z / float(t), y).item() for t in adaylar]
    return float(adaylar[int(np.argmin(kayiplar))])


def ayar_egit(ayar, train, val, tokenizer, epoch_sayisi, en_iyi, cikti, rapor):
    random.seed(TOHUM)
    np.random.seed(TOHUM)
    torch.manual_seed(TOHUM)

    model = BertForSequenceClassification.from_pretrained(
        TABAN,
        local_files_only=True,
        num_labels=len(ETIKETLER),
        id2label=dict(enumerate(ETIKETLER)),
        label2id=E2I,
    )
    optimizer = torch.optim.AdamW(parametre_gruplari(model, ayar))
    egitim = yukleyici(train, tokenizer, karistir=True)
    toplam_adim = len(egitim) * epoch_sayisi
    zamanlayici = get_linear_schedule_with_warmup(optimizer, int(toplam_adim * ISINMA_ORANI), toplam_adim)

    def yaz(satir):
        print(satir)
        rapor.append(satir)
        if not cikti.exists():
            cikti.mkdir(parents=True)
        (cikti / "egitim_raporu.txt").write_text("\n".join(rapor) + "\n", encoding="utf-8")

    yaz(f"\n=== {ayar['ad']}: {ayar} ===")
    baslangic = time.time()
    ayar_en_iyi_f1, iyilesmeyen = -1.0, 0

    for epoch in range(1, epoch_sayisi + 1):
        model.train()
        toplam = 0.0
        for i, (girdi, etiket) in enumerate(egitim, 1):
            optimizer.zero_grad()
            kayip = F.cross_entropy(model(**girdi).logits, etiket, label_smoothing=ayar["yumusatma"])
            kayip.backward()
            torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
            optimizer.step()
            zamanlayici.step()
            toplam += kayip.item()
            if i % 20 == 0:
                print(f"  epoch {epoch} adım {i}/{len(egitim)}  kayıp {toplam / i:.4f}  "
                      f"{(time.time() - baslangic) / 60:.1f} dk", flush=True)

        z, y = logitler(model, val, tokenizer)
        val_kayip = F.cross_entropy(z, y).item()  # ayarlar arası kıyas için yumuşatmasız
        tahmin = z.argmax(dim=1).numpy()
        val_acc = accuracy_score(y.numpy(), tahmin)
        val_f1 = f1_score(y.numpy(), tahmin, average="macro", zero_division=0)
        yaz(f"Epoch {epoch}: train kaybı {toplam / len(egitim):.4f} | val kaybı {val_kayip:.4f} | "
            f"val doğruluk %{val_acc * 100:.1f} | val makro F1 {val_f1:.4f} | "
            f"{(time.time() - baslangic) / 60:.1f} dk")

        if val_f1 > en_iyi["f1"] or (val_f1 == en_iyi["f1"] and val_kayip < en_iyi["kayip"]):
            sicaklik = sicaklik_bul(z, y)
            en_iyi.update(f1=val_f1, kayip=val_kayip, ayar=ayar["ad"], epoch=epoch, sicaklik=sicaklik)
            model.save_pretrained(cikti)
            tokenizer.save_pretrained(cikti)
            (cikti / "kalibrasyon.json").write_text(json.dumps(
                {"sicaklik": sicaklik, "ayar": ayar["ad"], "epoch": epoch,
                 "val_makro_f1": val_f1, "val_kaybi": val_kayip}, indent=2), encoding="utf-8")
            yaz(f"  -> şimdiye kadarki en iyi model kaydedildi (sıcaklık {sicaklik:.2f})")

        if val_f1 > ayar_en_iyi_f1:
            ayar_en_iyi_f1, iyilesmeyen = val_f1, 0
        else:
            iyilesmeyen += 1
            if iyilesmeyen >= SABIR:
                yaz(f"  {SABIR} epoch iyileşme yok, bu ayar erken bitirildi")
                break


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--deneme", action="store_true")
    ap.add_argument("--cikti", type=Path, default=CIKTI)
    args = ap.parse_args()
    sys.stdout.reconfigure(encoding="utf-8", line_buffering=True)

    train, val = oku("train.jsonl"), oku("val.jsonl")
    epoch_sayisi = EPOCH
    if args.deneme:
        train, val, epoch_sayisi = train[:32], val[:16], 1

    tokenizer = AutoTokenizer.from_pretrained(TABAN, local_files_only=True)
    rapor = [f"train {len(train)}, val {len(val)}, {epoch_sayisi} epoch'a kadar, {len(AYARLAR)} ayar"]
    print(rapor[0])
    en_iyi = {"f1": -1.0, "kayip": float("inf")}
    baslangic = time.time()

    for ayar in AYARLAR:
        ayar_egit(ayar, train, val, tokenizer, epoch_sayisi, en_iyi, args.cikti, rapor)

    son = (f"\nSEÇİLEN: {en_iyi['ayar']}, epoch {en_iyi['epoch']}, val makro F1 {en_iyi['f1']:.4f}, "
           f"val kaybı {en_iyi['kayip']:.4f}, sıcaklık {en_iyi['sicaklik']:.2f}. "
           f"Toplam süre {(time.time() - baslangic) / 60:.1f} dk")
    print(son)
    rapor.append(son)
    (args.cikti / "egitim_raporu.txt").write_text("\n".join(rapor) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
