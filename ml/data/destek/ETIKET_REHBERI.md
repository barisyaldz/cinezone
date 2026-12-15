# Destek Talebi Etiket Rehberi

Model girdisi: `konu + [SEP] + ilk mesaj`. Etiketler `SupportCategory` enum'uyla birebir aynı (8 sınıf).
Bir metin tek etikete sahiptir; kararsız kalınan durumlarda aşağıdaki **sınır kuralları** geçerlidir.

| Etiket | Kapsam |
|---|---|
| PAYMENT | Abonelik, ödeme, kart çekimi, iade, fatura, paket değişikliği, kupon/indirim kodu, otomatik yenileme |
| ACCOUNT | Giriş yapamama, şifre, e-posta doğrulama, kullanıcı adı/e-posta değişikliği, profil ayarları, hesap silme, veri kopyası, hesabın ele geçirilmesi, şüpheli giriş |
| BAN_APPEAL | Kullanıcının **kendi** hesabına/IP'sine verilmiş ban veya kısıtlamaya (yorum yasağı, mesaj kısıtlaması, süreli ban) itiraz ya da soru |
| CONTENT | Belirli bir film/dizi ile ilgili: yanlış bilgi, poster, oyuncu, puan, altyazı/dublaj eksik veya kayık, fragman yanlış, bölüm eksik, film/dizi ekleme isteği |
| TECHNICAL | Sitenin/uygulamanın genel çalışması: video oynatma hatası, sayfa açılmıyor, donma, yavaşlık, buton çalışmıyor, bildirim gelmiyor, arama bozuk |
| COMMUNITY | Diğer kullanıcıların davranışı: yorum/mesaj şikâyeti, spoiler, küfür, taciz, spam, sahte hesap; kendi yorumu silindiyse (hesap cezası yoksa) itiraz |
| SUGGESTION | Yeni özellik, arayüz iyileştirme, genel geri bildirim ve memnuniyet |
| OTHER | Selam/teşekkür/test mesajı, alakasız konular (iş başvurusu, reklam, iş birliği, ödev), anlamsız metin |

## Sınır kuralları
1. **Ceza kimde?** Kullanıcının kendisine yaptırım (ban, yasak, kısıtlama) varsa → BAN_APPEAL. Sadece yorumu silindiyse veya başkasını şikâyet ediyorsa → COMMUNITY.
2. **Tek film mi, her şey mi?** Sorun belirli bir filmin içeriğinde (altyazısı kayık, sesi yok, yanlış bölüm) → CONTENT. Hiçbir video açılmıyor / oynatıcı çöküyor → TECHNICAL.
3. **Film ekleme isteği** → CONTENT (katalog ekibi). Siteye yeni *özellik* isteği → SUGGESTION.
4. **Giriş yapamıyorum + "banlandım" yazıyor** → BAN_APPEAL. Şifre hatası / kod gelmiyor → ACCOUNT.
5. **Doğrulama e-postası gelmiyor** → ACCOUNT (e-posta altyapısı değil, hesap süreci). Bildirim e-postaları genel olarak gelmiyor → TECHNICAL.
6. **Ödeme sayfası hata veriyor ve para çekildi** → PAYMENT (para söz konusuysa her zaman PAYMENT).
7. **Hesabım çalındı, biri yorum yazıyor** → ACCOUNT (önce güvenlik). Ayrı SECURITY sınıfı yok.
8. **Kendi profili** (fotoğraf, biyografi, ad, gizlilik) kaydedilmiyor/değişmiyor → ACCOUNT, hata gibi görünse bile.
   Başkalarının profil sayfası açılmıyor → TECHNICAL.
9. **Mesaj atamıyorum:** "kısıtlandınız/yasak" uyarısı varsa → BAN_APPEAL; hata veriyor/gitmiyor → TECHNICAL;
   biri bana rahatsız edici mesaj atıyor → COMMUNITY.
10. **Teşekkür:** platformun bir özelliğine/tasarımına dair memnuniyet → SUGGESTION; sadece "teşekkürler",
    "sorunum çözüldü", destek ekibine teşekkür → OTHER.
11. Şikâyet + öneri karışıksa, kullanıcının **istediği eylem** belirler: "düzeltin" → ilgili sorun sınıfı, "şöyle olsa güzel olur" → SUGGESTION.

## Yazım stilleri (`s` alanı, Lavoir'dan uyarlandı)
1 kısa ve öz · 2 sinirli · 3 kibar ama kafası karışık · 4 resmî e-posta · 5 küçük harf, noktalamasız ·
6 alakasız günlük ayrıntı içeren · 7 yazım hatalı gündelik · 8 madde işaretli · 9 Türkçe karaktersiz · 10 ayrıntılı, arka plan hikâyeli

## Kaynak ve lisans
Metinler film platformu için sıfırdan yazılmış sentetik verilerdir. Stil şeması
moganai/lavoir-dialogues-tr (CC BY 4.0) veri setinden uyarlanmıştır.
