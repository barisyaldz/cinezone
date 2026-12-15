"""Siteye Türkçe örnek veri ekler: kullanıcılar, adminler, yorumlar, puanlar, beğeniler,
mesajlar, şikâyetler, destek talepleri ve bunların bildirimleri.

Bu betik veritabanına bağlanmaz, yalnızca SQL üretir. Kullanım (Git Bash, proje kökünden):

  Ekle: python scripts/ornek_veri.py ekle SIFRE | docker exec -i justwatch-db psql -q -v ON_ERROR_STOP=1 --single-transaction -U jwuser -d justwatch
  Sil : python scripts/ornek_veri.py sil        | docker exec -i justwatch-db psql -q -v ON_ERROR_STOP=1 --single-transaction -U jwuser -d justwatch

Örnek hesapların hepsi @ornek.test adresli (".test" gerçek bir alan adı olamaz) ve aynı
şifreyi kullanır. "sil" yalnızca bu hesapları ve onlara bağlı kayıtları kaldırır.
Tek işlem içinde çalışır: hata olursa hiçbir şey eklenmez. İkinci kez "ekle" e-posta
çakışması verir; önce "sil" çalıştırın.

Kayıtlar uygulamanın kurallarına uyar: yorum/puan/beğeni için filmden en az 20 dakika,
"Mutlaka İzle" için en az %75 izleme süresi (WatchGateService); bildirim metinleri
ReportService, SupportService ve MessageService ile aynıdır.
"""
import random
import sys

ALAN = "ornek.test"

# anahtar: (görünen ad, rol, kaç gün önce kayıt oldu, ekip unvanları)
KISILER = {
    "elif.admin": ("Elif Karaca", "ADMIN", 120, ["Moderasyon Ekibi"]),
    "murat.admin": ("Murat Aydın", "ADMIN", 118, ["Hesap Ekibi", "Ödeme Ekibi"]),
    "selin.admin": ("Selin Öztürk", "ADMIN", 110, ["İçerik Ekibi"]),
    "kerem.admin": ("Kerem Şahin", "ADMIN", 96, ["Teknik Ekip"]),
    "gizem.admin": ("Gizem Yıldız", "ADMIN", 90, ["Genel Destek", "Moderasyon Ekibi"]),
    "ahmet": ("Ahmet Yılmaz", "USER", 88, []),
    "zeynep": ("Zeynep Kaya", "USER", 85, []),
    "mehmet": ("Mehmet Demir", "USER", 83, []),
    "ayse": ("Ayşe Çelik", "USER", 80, []),
    "emre": ("Emre Koç", "USER", 77, []),
    "fatma": ("Fatma Arslan", "USER", 74, []),
    "can": ("Can Doğan", "USER", 70, []),
    "merve": ("Merve Kılıç", "USER", 66, []),
    "burak": ("Burak Aslan", "USER", 63, []),
    "esra": ("Esra Güneş", "USER", 60, []),
    "oguz": ("Oğuz Polat", "USER", 57, []),
    "irem": ("İrem Şimşek", "USER", 52, []),
    "hakan": ("Hakan Özdemir", "USER", 48, []),
    "busra": ("Büşra Erdoğan", "USER", 45, []),
    "tolga": ("Tolga Yavuz", "USER", 41, []),
    "derya": ("Derya Aksoy", "USER", 38, []),
    "serkan": ("Serkan Bulut", "USER", 36, []),
    "nazli": ("Nazlı Uçar", "USER", 33, []),
    "yigit": ("Yiğit Çetin", "USER", 31, []),
    "ceren": ("Ceren Kurt", "USER", 30, []),
}

# anahtar: (TMDB no, süre dk, genel beğeni düzeyi 1-10)
FILMLER = {
    "matrix": (603, 136, 9), "inception": (27205, 148, 9), "interstellar": (157336, 169, 9),
    "dovus": (550, 139, 9), "forrest": (13, 142, 9), "gladyator": (98, 155, 8), "joker": (475557, 122, 8),
    "lalaland": (313369, 129, 7), "parazit": (496243, 133, 9), "pulp": (680, 154, 8), "yedi": (807, 127, 9),
    "zindan": (11324, 138, 8), "ruhlar": (129, 125, 9), "kara": (155, 152, 9), "baba": (238, 175, 9),
    "yesil": (497, 189, 9), "prestij": (1124, 131, 8), "esaret": (278, 142, 10), "titanik": (597, 194, 8),
    "whiplash": (244786, 107, 9), "coco": (354912, 105, 9), "ayla": (472454, 124, 8),
    "babam": (13393, 112, 9), "mucize": (637920, 132, 8), "anadolu": (74879, 163, 8),
    "kis": (265169, 196, 8), "ahlat": (418472, 188, 8), "kagit": (785534, 96, 7), "mustang": (336804, 97, 7),
}

# (film, kişi, puan, kaç gün önce, yorum, [(yanıtlayan, yanıt), ...])
YORUMLAR = [
    ("matrix", "ahmet", 10, 27, "Kaç yıl geçerse geçsin eskimiyor. Koridordaki çatışma sahnesini hâlâ ağzım açık izliyorum.",
     [("can", "Kesinlikle, o sahnede kullanılan kamera tekniği sonraki on yılın aksiyon filmlerini değiştirdi."),
      ("zeynep", "Ben de geçen hafta yeniden izledim, efektleri bugün bile göze batmıyor.")]),
    ("matrix", "emre", 9, 21, "Kırmızı hap mı mavi hap mı tartışmasını başlatan film. Felsefesi aksiyonunun önüne geçiyor, en çok da bunu seviyorum.", []),
    ("matrix", "busra", 8, 12, "Bilim kurguya mesafeliydim, arkadaş zoruyla izledim ve pişman olmadım. İlk yarım saat biraz kafa karıştırıyor, sonra her şey yerine oturuyor.",
     [("emre", "İkinci izleyişte ilk yarım saatteki bütün ipuçlarını fark ediyorsun, mutlaka tekrar izle.")]),
    ("matrix", "tolga", 9, 5, "Dublajı da orijinali de gayet iyi. Ses açık izlenmesi gereken filmlerden.", []),
    ("inception", "zeynep", 9, 26, "Rüya içinde rüya fikri ancak bu kadar anlaşılır anlatılabilirdi. Müzikler filmin yarısını sırtlıyor.",
     [("mehmet", "Müzikler gerçekten bambaşka, hâlâ çalışırken dinliyorum.")]),
    ("inception", "hakan", 8, 18, "Güzel film ama bence biraz fazla açıklama yapıyor. Seyirciye daha çok güvenebilirdi.",
     [("zeynep", "Açıklama olmasaydı yarımız üçüncü katmanda kaybolurduk bence :)")]),
    ("inception", "irem", 10, 9, "Son sahnede topacın dönüşü yüzünden arkadaşlarımla iki saat tartıştık. Bir filmden daha ne istenir?", []),
    ("interstellar", "ayse", 10, 25, "Baba kız ilişkisi beni mahvetti. Yıllar sonra gelen video mesajları sahnesinde gözyaşlarımı tutamadım.",
     [("fatma", "Aynı sahnede ben de ağladım, tek başıma izlememem gerekiyormuş."),
      ("oguz", "Kızım doğduktan sonra yeniden izledim, bu kez çok daha ağır geldi.")]),
    ("interstellar", "can", 9, 16, "Kara delik görselleri için gerçek fizik denklemleri kullanmışlar. Bilim tarafına gösterilen özen takdire şayan.", []),
    ("interstellar", "serkan", 7, 7, "Görsel olarak kusursuz ama son yarım saati bana biraz zorlama geldi. Yine de büyük ekranda izlenmeli.",
     [("can", "Sonuna ben de ilk başta ısınamamıştım, ikinci izleyişte daha çok sevdim.")]),
    ("dovus", "burak", 9, 24, "İlk kuralı çiğneyip yorum yazıyorum: mutlaka izleyin. Tüketim toplumuna atılmış sert bir tokat.",
     [("yigit", "Birinci kural neydi? :)")]),
    ("dovus", "derya", 8, 11, "Anlatıcının ses tonu ve kurgusu çok başarılı. Finali bilerek izlemek bile ayrı bir keyif veriyor.", []),
    ("forrest", "fatma", 10, 23, "Hayatın bir kutu çikolata olduğunu bu filmden öğrendim. Her izlediğimde hem gülüp hem ağlıyorum.", []),
    ("forrest", "yigit", 9, 14, "Saf bir insanın gözünden koca bir dönemi anlatmak çok zekice. Oyunculuk zaten tartışılmaz.",
     [("fatma", "Koşu sahnesinde insanın kalkıp koşası geliyor gerçekten.")]),
    ("gladyator", "mehmet", 9, 22, "Arenadaki ilk konuşma tüylerimi diken diken ediyor. Tarihî filmlerin zirvesi.", []),
    ("gladyator", "oguz", 8, 10, "Tarihsel hataları var ama duygusu o kadar güçlü ki umurumda olmadı.",
     [("mehmet", "Belgesel değil sonuçta, ben de o gözle izliyorum.")]),
    ("joker", "merve", 8, 20, "Rahatsız edici ama gözünüzü ayıramıyorsunuz. Merdiven sahnesi sinema tarihine geçti.",
     [("burak", "Rahatsız etmesi filmin başarısı bence, oyunculuk inanılmaz.")]),
    ("joker", "nazli", 6, 8, "Oyunculuk harika fakat hikâye beklediğim kadar derinleşmedi. Biraz abartıldığını düşünüyorum.", []),
    ("lalaland", "irem", 9, 19, "Renkler, müzikler, danslar… Finaldeki o bakışma ise bütün filmi özetliyor. Romantiklere tavsiye ederim.",
     [("merve", "O bakışma sahnesinden sonra bir süre konuşamadım.")]),
    ("lalaland", "hakan", 6, 6, "Müzikal sevmeyenlere göre değil. Çekimleri çok güzel ama ben hikâyeye giremedim.", []),
    ("parazit", "esra", 10, 22, "Komedi diye başlayıp gerilime dönüşmesi o kadar doğal ki ne zaman gerildiğinizi anlamıyorsunuz.",
     [("ahmet", "Yağmur sahnesinden sonra film bambaşka bir yere gidiyor.")]),
    ("parazit", "can", 9, 13, "Evin mimarisi bile sınıf farkını anlatıyor. Merdivenlere dikkat ederek izleyin.", []),
    ("parazit", "tolga", 8, 4, "Kore sinemasına bu filmle başladım, arkası da geldi. Benzer film önerisi olan var mı?",
     [("esra", "Aynı yönetmenin Cinayet Günlüğü filmini mutlaka izle, pişman olmazsın.")]),
    ("pulp", "burak", 9, 17, "Diyalogları ezbere biliyorum artık. Karışık zaman akışı ilk başta şaşırtıyor ama her parça yerine oturuyor.", []),
    ("pulp", "ceren", 7, 5, "Kült olduğunu biliyorum ama şiddet dozu bana biraz fazla geldi. Dans sahnesi ise efsane.", []),
    ("yedi", "serkan", 9, 21, "Yağmurlu, karanlık atmosferi insanın içine işliyor. Kutu sahnesi geldiğinde nefesimi tuttum.",
     [("derya", "İlk kez izleyecek olanlar yorumları okumadan izlesin, sonu çok çarpıcı.")]),
    ("yedi", "ahmet", 9, 9, "Polisiye seviyorsanız listenizin ilk sırasına koyun. Her ipucunun bir karşılığı var.", []),
    ("zindan", "derya", 8, 20, "Finalde bütün filmi kafamda baştan sardım. Aslında adam başından beri hastaydı, doktoru da ortağı rolündeydi.", []),
    ("zindan", "zeynep", 8, 12, "Sis, ada, fırtına… Atmosfer tek başına izlemeye değer. Sonunu tahmin edemedim.",
     [("hakan", "Ben ortalarda şüphelenmiştim ama yine de ters köşe oldum.")]),
    ("ruhlar", "ceren", 10, 18, "Çocukken izlemiştim, büyüyünce bambaşka bir film çıktı karşıma. Her karesi tablo gibi.",
     [("nazli", "Tren sahnesini duvar kâğıdı yaptım, o kadar huzurlu ki.")]),
    ("ruhlar", "busra", 9, 7, "Animasyon çocuk işi diyenlere izlettiğim ilk film. Şimdiye kadar fikrini değiştirmeyen olmadı.", []),
    ("kara", "yigit", 10, 23, "Kahramandan çok kötü karakteri konuşulan film. Sorgu odası sahnesi bir oyunculuk dersi.",
     [("burak", "Katılıyorum, her sahnede gerilim bir basamak daha artıyor."),
      ("serkan", "Çizgi roman uyarlaması olduğunu unutuyorsunuz, resmen suç draması.")]),
    ("kara", "emre", 9, 15, "Açılıştaki banka soygunu bile başlı başına kısa film gibi.", []),
    ("baba", "oguz", 10, 24, "Ailece her yıl en az bir kez izleriz. Düğün sahnesinden vaftiz sahnesine kadar kusursuz bir anlatım.", []),
    ("baba", "mehmet", 10, 11, "Temposu yavaş diyenler var, bence tam olması gerektiği kadar. Sabırla izleyin, karşılığını veriyor.",
     [("oguz", "Aynen, acele etmeden anlatması en büyük gücü.")]),
    ("yesil", "fatma", 10, 19, "Üç saatin nasıl geçtiğini anlamadım. Mendillerinizi hazırlayın.",
     [("ayse", "Ben hazırlamamıştım, hata etmişim.")]),
    ("yesil", "nazli", 9, 6, "İyilik ve adalet üzerine izlediğim en dokunaklı film. Küçük fare bile unutulmaz bir karakter.", []),
    ("prestij", "hakan", 9, 16, "Film de bir sihirbazlık gösterisi gibi kurulmuş: baktığınız hâlde göremiyorsunuz.", []),
    ("prestij", "irem", 8, 8, "İkinci kez izleyince her şeyin aslında en baştan söylendiğini fark ettim. Çok zekice yazılmış.",
     [("hakan", "Günlük sahneleri özellikle ikinci izleyişte bambaşka anlam kazanıyor.")]),
    ("esaret", "ahmet", 10, 28, "Umut üzerine yapılmış en güzel film. Morali bozuk olan herkese bunu öneriyorum.",
     [("merve", "Zor bir dönemimde izledim, gerçekten iyi geldi. Teşekkürler öneri için."),
      ("yigit", "Yağmur altındaki o sahne… Başka söze gerek yok.")]),
    ("esaret", "ayse", 10, 14, "Listelerde hep birinci olmasını abartı sanırdım. İzleyince hak verdim.", []),
    ("esaret", "tolga", 9, 3, "Anlatıcının sesi, dostluk hikâyesi, finali… Eksiksiz bir film.", []),
    ("titanik", "merve", 9, 17, "Sonunu bile bile her seferinde başka bir son umuyorum. Müziği duyunca gözüm doluyor.",
     [("burak", "O kapıda iki kişilik yer vardı, bu konuda ısrarcıyım.")]),
    ("titanik", "serkan", 7, 5, "İlk yarısı uzun ama batış sahneleri bugün bile etkileyici.", []),
    ("whiplash", "can", 10, 15, "Son on dakikada koltuğun ucuna geldim. Davul çalmayı bırakmış biri olarak yeniden başladım.",
     [("emre", "Ne güzel haber! Finaldeki solo için benim de ellerim terledi.")]),
    ("whiplash", "derya", 9, 4, "Başarı için bu kadar baskı gerekli mi sorusunu günlerce düşündürdü. Öğretmen karakteri korkutucu derecede gerçek.", []),
    ("coco", "busra", 10, 13, "Dedemi kaybettikten sonra izledim. Hatırlamanın ne demek olduğunu bundan güzel anlatan film yok.",
     [("fatma", "Başınız sağ olsun. Şarkı sahnesinde ben de anneannemi düşündüm.")]),
    ("coco", "nazli", 9, 6, "Yeğenimle izledik, o güldü ben ağladım. Her yaşa hitap ediyor.", []),
    ("ayla", "fatma", 9, 21, "Gerçek bir hikâye olduğunu bilmek duyguyu ikiye katlıyor. Sonundaki gerçek görüntülerde dağıldım.",
     [("oguz", "O görüntülerde salonda ağlamayan kalmamıştı.")]),
    ("ayla", "mehmet", 8, 10, "Savaş filmi gibi başlayıp insan hikâyesine dönüşüyor. Küçük oyuncu inanılmaz doğal.", []),
    ("babam", "ayse", 10, 20, "Türk sinemasının en dokunaklı filmlerinden. Dede ile torunun sahneleri içimi ısıttı, sonu ise yaktı.",
     [("ahmet", "Her izlediğimde babamı arıyorum, öyle bir etkisi var.")]),
    ("babam", "ceren", 9, 9, "Ailecek izlemeye niyetlendik, film bittiğinde kimse birbirinin yüzüne bakamadı.", []),
    ("babam", "yigit", 10, 2, "Baba oğul arasında söylenemeyenleri bu kadar güzel anlatan başka film bilmiyorum.", []),
    ("mucize", "esra", 8, 18, "Orijinalini de izlemiştim, bizim uyarlama duygusal olarak daha ağır. Oyunculuklar çok başarılı.",
     [("irem", "Orijinalinde mizah biraz daha fazla, ikisini de ayrı seviyorum.")]),
    ("mucize", "tolga", 7, 7, "Güzel film ama seyirciyi ağlatmak için fazla zorluyor gibi geldi bana.", []),
    ("anadolu", "hakan", 9, 14, "Bozkırda gece, araba farları ve uzun suskunluklar. Sabırlı seyirciye büyük ödül veriyor.", []),
    ("anadolu", "derya", 8, 5, "Elma sahnesini hâlâ düşünüyorum. Hiçbir şey olmuyor gibi ama her şey oluyor.",
     [("hakan", "Filmi tek cümleyle özetlemişsin, çok doğru.")]),
    ("kis", "zeynep", 8, 11, "Kapadokya'nın kışı ve insanın içindeki kış. Diyaloglar tiyatro tadında.", []),
    ("kis", "burak", 6, 4, "Görüntüler çok iyi ama üç saatten fazla sürmesi beni yordu. Bölerek izlemek zorunda kaldım.",
     [("zeynep", "Ben de ikiye bölerek izledim, öyle daha rahat sindiriliyor.")]),
    ("ahlat", "irem", 8, 8, "Taşrada genç olmanın sıkışmışlığını birebir yaşattı. Baba karakterine önce kızdım, sonra hak verdim.", []),
    ("kagit", "merve", 8, 9, "İstanbul'un görmezden gelinen sokaklarını anlatıyor. Finali beklemiyordum, çok etkiledi.",
     [("ceren", "Finalden sonra başa dönüp bazı sahneleri tekrar izledim.")]),
    ("kagit", "serkan", 7, 3, "Başrol oyuncusu filmi tek başına taşıyor. Senaryoda birkaç boşluk var ama izletiyor.", []),
    ("mustang", "ceren", 8, 12, "Beş kız kardeşin dayanışması çok güçlü anlatılmış. Hem öfkelendim hem umutlandım.", []),
    ("mustang", "esra", 7, 6, "Konu çok önemli, oyuncular harika. Bazı sahneler bana biraz abartılı geldi.", []),
]
# Şikâyet edilen, kurallara uymayan yorumlar
KOTU_YORUMLAR = {
    "reklam": ("yedi", "tolga", 4, 3, "Film izlemekle uğraşmayın, evden para kazanmak isteyen profilimden yazsın, ilk gelen on kişiye hediye var!!!"),
    "hakaret": ("lalaland", "serkan", 3, 2, "Bu filmi beğenen herkes zevksizdir, sinemadan zerre anlamıyorsunuz, gidin çizgi film izleyin."),
}

# (kişi 1, kişi 2, kaç gün önce, [(gönderen 0/1, metin), ...], son mesajlar okundu mu)
SOHBETLER = [
    ("ahmet", "zeynep", 6, [(0, "Selam Zeynep, Inception yorumunu okudum, çok güzel yazmışsın."), (1, "Teşekkür ederim Ahmet! Senin Matrix yorumunu da beğenmiştim."), (0, "Bu hafta sonu ne izleyeceksin? Öneriye açığım."), (1, "Prestij'i izlemediysen onu öneririm, tam senlik."), (0, "İzlememiştim, listeme ekledim. İzleyince yazarım."), (1, "Bekliyorum, sonunu tahmin etmeye çalış :)")], True),
    ("can", "emre", 4, [(0, "Whiplash'ten sonra gerçekten davula geri döndüm, inanır mısın?"), (1, "Harikasın! Kaç yıl ara vermiştin?"), (0, "Neredeyse sekiz yıl. Komşular pek memnun değil tabii."), (1, "Elektronik davul al, kulaklıkla çalarsın."), (0, "Mantıklı, ikinci el bakayım.")], False),
    ("fatma", "ayse", 5, [(0, "Merhaba Ayşe, Yeşil Yol yorumuma verdiğin cevaba çok güldüm."), (1, "Merhaba Fatma, mendil konusunda ciddiydim :)"), (0, "Sıradaki ağlatacak filmim ne olsun?"), (1, "Babam ve Oğlum'u izlemediysen mutlaka izle."), (0, "İzledim, bir hafta kendime gelemedim."), (1, "O zaman biraz ara verip komedi izleyelim.")], True),
    ("merve", "irem", 3, [(0, "İrem, cuma akşamı film gecesi yapıyoruz, gelir misin?"), (1, "Çok isterim! Ne izliyoruz?"), (0, "La La Land ile Titanik arasında kaldık."), (1, "Oyum La La Land'e, Titanik için uzun bir pazar lazım."), (0, "Tamamdır, saat sekizde bende."), (1, "Mısırı ben getiriyorum.")], False),
    ("burak", "yigit", 8, [(0, "Dövüş Kulübü yorumundaki soruna cevap veremiyorum, kural gereği."), (1, "Haha, tamam anladım. Film gerçekten o kadar iyi mi?"), (0, "İzle, sonra ikinci kez izlemek isteyeceksin."), (1, "Bu akşam tekrar başlıyorum.")], True),
    ("hakan", "derya", 4.5, [(0, "Bir Zamanlar Anadolu'da yorumunu okudum, elma sahnesini ben de çok severim."), (1, "Çok sade ama unutulmuyor, değil mi?"), (0, "Evet. Aynı yönetmenin Kış Uykusu filmini izledin mi?"), (1, "Henüz değil, süresi gözümü korkutuyor."), (0, "İki akşama böl, değiyor.")], True),
    ("esra", "tolga", 2, [(1, "Merhaba Esra, önerdiğin Kore filmini izledim."), (0, "Nasıl buldun?"), (1, "Müthişti, sonunda öylece ekrana baktım."), (0, "Sıradaki önerim İhtiyar Delikanlı ama hazırlıklı ol, sert bir film."), (1, "Not aldım, teşekkürler.")], False),
    ("busra", "nazli", 5, [(0, "Nazlı, yeğeninle izleyebileceğin başka animasyonlar da var, liste yapayım mı?"), (1, "Çok sevinirim! Altı yaşında, korkunç olmasın."), (0, "Komşum Totoro ile başlayın, çok tatlı."), (1, "Hemen bakıyorum, çok teşekkür ederim.")], True),
    ("mehmet", "oguz", 9, [(0, "Oğuz, Baba serisinin üçüncüsü izlenir mi sence?"), (1, "İlk ikisi kadar değil ama hikâyeyi tamamlıyor, izle."), (0, "Peki ikinci film birinciden iyi mi?"), (1, "Orası büyük tartışma, bence birinci."), (0, "Ben de öyle düşünüyorum.")], True),
    ("ceren", "zeynep", 1, [(0, "Merhaba, Kış Uykusu yorumun sayesinde filme başladım."), (1, "Ne güzel! Neredesin şu an?"), (0, "İlk yarısı bitti, kardeşler arasındaki konuşma çok iyiydi."), (1, "Asıl ikinci yarıda güzelleşiyor, spoiler vermeyeyim.")], False),
    ("serkan", "merve", 2, [(0, "Titanik yorumun çok saçmaydı, sen filmden anlamıyorsun."), (1, "Beğenmemekte özgürsün ama üslubuna dikkat eder misin?"), (0, "Seninle mi uğraşacağım, yazma bir daha buraya.")], False),
    ("ahmet", "can", 10, [(0, "Interstellar'daki kara delik bilgisi nereden?"), (1, "Filmin bilim danışmanının kitabında anlatılıyor."), (0, "Süper, kitabı da bulurum o zaman.")], True),
]
# Şikâyet edilen özel mesaj: SOHBETLER'deki konuşma ve satır numarası
SIKAYET_MESAJI = (10, 0)

# (tür, hedef, şikâyet eden, kaç gün önce, şikâyet metni, çözüm: None ya da (admin, yanıt))
SIKAYETLER = [
    ("COMMENT", "reklam", "ahmet", 2.5, "Bu yorum filmle ilgili değil, açıkça reklam ve dolandırıcılık gibi görünüyor.", None),
    ("COMMENT", "reklam", "nazli", 2, "Para kazanma vaadiyle insanları profiline çekmeye çalışıyor, kaldırılmasını rica ederim.", None),
    ("COMMENT", "hakaret", "irem", 1.5, "Filmi beğenen herkese hakaret ediyor. Topluluk kurallarına aykırı olduğunu düşünüyorum.", None),
    ("MESSAGE", SIKAYET_MESAJI, "merve", 1.4, "Bu kullanıcı özel mesajdan beni küçümseyen ve rahatsız eden mesajlar gönderiyor.", None),
    ("VIDEO", "kagit", "ceren", 1, "Filmin afişi yüklenmiyor, sayfada boş kutu görünüyor.", None),
    ("VIDEO", "mucize", "esra", 12, "Filmin özeti Türkçe değil, İngilizce görünüyor. Düzeltilebilir mi?", ("selin.admin", "Bildiriminiz için teşekkürler. Özet metinlerini Türkçeye çevirme işini planımıza aldık.")),
    ("COMMENT", "spoiler", "yigit", 11, "Yorumda filmin sonu açıkça yazılmış, izlemeyenler için keyfi kaçıyor.", ("elif.admin", "Yorumu spoiler olarak işaretledik, artık bulanık gösteriliyor. Duyarlılığınız için teşekkürler.")),
]

# (kategori, kişi, kaç gün önce, konu, [(admin ya da None=kullanıcı, metin), ...], kapalı mı)
TALEPLER = [
    ("PAYMENT", "hakan", 1.2, "Kartımdan iki kez ücret çekildi", [(None, "Merhaba, bu ay abonelik ücreti kartımdan iki kez çekilmiş. Fazla çekilen tutarın iadesini rica ediyorum.")], False),
    ("ACCOUNT", "busra", 0.8, "E-posta adresimi değiştirmek istiyorum", [(None, "Merhaba, okul e-postamla kayıt olmuştum ama yakında mezun oluyorum. Hesabımı kaybetmeden adresimi nasıl değiştirebilirim?")], False),
    ("TECHNICAL", "oguz", 0.5, "Film oynatılırken ses gecikiyor", [(None, "Matrix'i izlerken yaklaşık yirmi dakika sonra ses görüntünün gerisinde kalıyor. Sayfayı yenileyince düzeliyor ama tekrar oluyor. Chrome kullanıyorum.")], False),
    ("CONTENT", "derya", 3, "Kış Uykusu Türkçe adıyla bulunamıyor", [(None, "Türk filmleri sitede İngilizce adlarıyla listeleniyor. Kış Uykusu yazınca film çıkmıyor, Winter Sleep yazmak gerekiyor."), ("selin.admin", "Merhaba, çok haklısınız. Aramada Türkçe adların da bulunması için çalışıyoruz."), (None, "Harika, ilginiz için teşekkür ederim. Aynı durum Babam ve Oğlum için de geçerli.")], False),
    ("COMMUNITY", "merve", 1.3, "Bir kullanıcı beni rahatsız ediyor", [(None, "Serkan Bulut adlı kullanıcı hem yorumlarda hem özel mesajda kırıcı konuşuyor. Mesajını da bildirdim, ilgilenmenizi rica ederim."), ("elif.admin", "Merhaba, bildiriminizi aldık ve inceliyoruz. Bu sırada kullanıcıyı mesajlar sayfasından engelleyebilirsiniz.")], False),
    ("SUGGESTION", "can", 6, "Ortak izleme listesi önerisi", [(None, "Arkadaşlarla birlikte düzenleyebileceğimiz ortak bir izleme listesi olsa çok güzel olurdu."), ("gizem.admin", "Güzel fikir, öneriniz ekibe iletildi. Katkınız için teşekkürler!")], False),
    ("ACCOUNT", "ayse", 15, "Şifre sıfırlama kodu gelmedi", [(None, "Şifremi sıfırlamak istedim ama kod e-postama ulaşmadı."), ("murat.admin", "Merhaba, spam klasörünüzü kontrol edebilir misiniz? Kodlar üç dakika geçerli, süresi dolduysa yenisini isteyebilirsiniz."), (None, "Evet, spam klasörüne düşmüş. Çok teşekkür ederim.")], True),
    ("OTHER", "yigit", 0.2, "Emeğinize sağlık", [(None, "Bir sorunum yok, sadece siteyi çok beğendiğimi söylemek istedim. Türk filmlerinin artmasını dört gözle bekliyorum.")], False),
]

TUR_ADI = {"COMMENT": "Yorum", "MESSAGE": "Mesaj", "VIDEO": "Film"}
KATEGORI_ADI = {"PAYMENT": "Ödeme ve Faturalandırma", "ACCOUNT": "Hesap ve Giriş", "CONTENT": "İçerik", "TECHNICAL": "Teknik Sorun",
                "COMMUNITY": "Topluluk ve Şikayet", "SUGGESTION": "Öneri ve Geri Bildirim", "OTHER": "Diğer"}

cikti = []


def q(metin):
    return "NULL" if metin is None else "'" + metin.replace("'", "''") + "'"


def once(gun):
    """Şimdiden 'gun' gün öncesi (en az birkaç saniye: hiçbir kayıt gelecekte olmasın)."""
    return f"(now() - interval '{max(int(gun * 86400), 5)} seconds')"


def sql(satir):
    cikti.append(satir + ";")


def sql_id(ad, satir):
    """INSERT/SELECT'in döndürdüğü id'yi psql değişkenine alır; sonra :ad_id ile kullanılır."""
    cikti.append(f"{satir} \\gset {ad}_")


def u(k):
    return f":u_{k.replace('.', '_')}_id"


def bildirim(hedefler, tur, baslik, metin, ilgili, baglanti, gun, okundu=False):
    """hedefler: bildirimi alacak kullanıcıların id'sini döndüren SQL sorgusu."""
    sql("INSERT INTO notification(user_id, type, title, message, related_id, link, is_read, created_at) "
        f"SELECT x.id, {q(tur)}, {baslik}, {metin}, {ilgili}, {baglanti}, {str(okundu).lower()}, {once(gun)} FROM ({hedefler}) x(id)")


def ekle(sifre):
    r = random.Random(42)
    normal = [k for k, v in KISILER.items() if v[1] == "USER"]
    cikti.append("SET TIME ZONE 'Europe/Istanbul';")
    cikti.append("SET client_min_messages = warning;")
    # BCrypt özeti veritabanında üretilir; eklenti aynı işlemde geri kaldırılır.
    cikti.append("CREATE EXTENSION pgcrypto;")
    for k, (ad, rol, gun, _) in KISILER.items():
        sql_id(f"u_{k.replace('.', '_')}",
               "INSERT INTO users(email, password_hash, display_name, role, enabled, created_at, updated_at) VALUES "
               f"({q(k + '@' + ALAN)}, crypt({q(sifre)}, gen_salt('bf', 10)), {q(ad)}, {q(rol)}, true, {once(gun)}, {once(gun)}) RETURNING id")
    cikti.append("DROP EXTENSION pgcrypto;")
    for k, (_, _, _, unvanlar) in KISILER.items():
        for unvan in unvanlar:
            sql(f"INSERT INTO user_staff_roles(user_id, role_id) VALUES ({u(k)}, (SELECT id FROM staff_roles WHERE name = {q(unvan)}))")
    for k, (tmdb, _, _) in FILMLER.items():
        sql_id(f"f_{k}", f"SELECT id FROM video WHERE tmdb_id = {tmdb}")

    izleme = {}  # (kişi, film) -> (saniye, kaç gün önce)

    def izledi(kisi, film, gun, oran=None):
        sure = FILMLER[film][1] * 60
        sn = max(int(sure * (oran or r.choice([1, 1, 1, .97, .92, .85, .8]))), 1300)
        eski = izleme.get((kisi, film), (0, 0))
        izleme[(kisi, film)] = (max(sn, eski[0]), max(gun, eski[1]))

    puanlar, begeniler, yorumlar = {}, set(), {}

    # Yorumlar, yanıtları ve yorum beğenileri
    tum = [(*y, None) for y in YORUMLAR] + [(*y, [], ad) for ad, y in KOTU_YORUMLAR.items()]
    for n, (film, kisi, puan, gun, metin, yanitlar, ad) in enumerate(tum):
        ad = ad or ("spoiler" if (film, kisi) == ("zindan", "derya") else f"{n}")
        yorumlar[ad] = (film, kisi, metin)
        izledi(kisi, film, gun + .1)
        puanlar[(kisi, film)] = (puan, gun)
        if puan >= 8:
            begeniler.add((kisi, film))
        spoiler = ad == "spoiler"
        sql_id(f"y_{ad}", "INSERT INTO video_comments(user_id, video_id, comment, is_edited, created_at, low_quality, quality_source, spoiler, spoiler_marked_by) VALUES "
               f"({u(kisi)}, :f_{film}_id, {q(metin)}, false, {once(gun)}, false, 'rules-v1', {'true' if spoiler else 'NULL'}, {u('elif.admin') if spoiler else 'NULL'}) RETURNING id")
        for i, (yk, ym) in enumerate(yanitlar):
            izledi(yk, film, gun + .5)
            sql("INSERT INTO video_comments(user_id, video_id, comment, parent_id, is_edited, created_at, low_quality, quality_source) VALUES "
                f"({u(yk)}, :f_{film}_id, {q(ym)}, :y_{ad}_id, false, {once(gun - .3 - i * .4)}, false, 'rules-v1')")
        if ad not in KOTU_YORUMLAR:
            for bk in r.sample([x for x in normal if x != kisi], r.randint(0, 5)):
                sql(f"INSERT INTO comment_likes(user_id, comment_id, created_at) VALUES ({u(bk)}, :y_{ad}_id, {once(gun * r.uniform(.1, .9))})")

    # Yorumsuz puan ve beğeniler
    for kisi in normal:
        for film in r.sample(list(FILMLER), r.randint(8, 14)):
            if (kisi, film) in puanlar:
                continue
            gun = r.uniform(1, 28)
            izledi(kisi, film, gun + .1)
            puan = min(10, max(3, FILMLER[film][2] + r.choice([-2, -1, -1, 0, 0, 0, 1, 1])))
            puanlar[(kisi, film)] = (puan, gun)
            if puan >= 8 and r.random() < .75:
                begeniler.add((kisi, film))
    for (kisi, film), (puan, gun) in puanlar.items():
        sql(f"INSERT INTO video_ratings(user_id, video_id, rating, created_at, updated_at) VALUES ({u(kisi)}, :f_{film}_id, {puan}, {once(gun)}, {once(gun)})")
    for kisi, film in sorted(begeniler):
        sql(f"INSERT INTO video_likes(user_id, video_id, created_at) VALUES ({u(kisi)}, :f_{film}_id, {once(puanlar[(kisi, film)][1])})")

    # Yarım kalan filmler (Devam Et listesi)
    for kisi in normal:
        kalan = [f for f in FILMLER if (kisi, f) not in izleme]
        for film in r.sample(kalan, min(2, len(kalan))):
            izledi(kisi, film, r.uniform(.2, 6), r.uniform(.25, .7))
            sn, gun = izleme[(kisi, film)]
            sql("INSERT INTO video_progress(user_id, video_id, position_seconds, duration_seconds, updated_at) VALUES "
                f"({u(kisi)}, :f_{film}_id, {sn}, {FILMLER[film][1] * 60}, {once(gun)})")
    for (kisi, film), (sn, gun) in izleme.items():
        sql(f"INSERT INTO video_watch_time(user_id, video_id, watched_seconds, updated_at) VALUES ({u(kisi)}, :f_{film}_id, {sn}, {once(gun)})")
        sql(f"INSERT INTO watch_history(user_id, video_id, watched_at) VALUES ({u(kisi)}, :f_{film}_id, {once(gun)})")

    # İzleme listesi (izlenmemişlerden) ve Mutlaka İzle (en az %75'i izlenmiş, yüksek puanlılardan)
    for kisi in normal:
        kalan = [f for f in FILMLER if (kisi, f) not in izleme]
        for film in r.sample(kalan, min(3, len(kalan))):
            sql(f"INSERT INTO watchlist_items(user_id, video_id, created_at) VALUES ({u(kisi)}, :f_{film}_id, {once(r.uniform(1, 20))})")
        iyi = [f for (k, f), (p, _) in puanlar.items() if k == kisi and p >= 9 and izleme[(k, f)][0] >= FILMLER[f][1] * 60 * .75]
        for film in r.sample(iyi, min(3, len(iyi))):
            sql(f"INSERT INTO must_watch(user_id, video_id, created_at) VALUES ({u(kisi)}, :f_{film}_id, {once(puanlar[(kisi, film)][1])})")

    # Mesajlar ve alıcılarına bildirim
    for s, (a, b, gun, satirlar, okundu) in enumerate(SOHBETLER):
        for i, (kim, metin) in enumerate(satirlar):
            gonderen, alici = (a, b) if kim == 0 else (b, a)
            gun -= r.uniform(.002, .02)
            # Yalnız sondaki cevapsız mesajlar okunmamış olabilir; öncekilere cevap yazılmış.
            oku = okundu or any(x[0] != kim for x in satirlar[i:])
            sql_id(f"m_{s}_{i}", "INSERT INTO messages(sender_id, receiver_id, content, created_at, is_read, is_deleted_by_sender, is_deleted_by_receiver) VALUES "
                   f"({u(gonderen)}, {u(alici)}, {q(metin)}, {once(gun)}, {str(oku).lower()}, false, false) RETURNING id")
            kisa = metin[:80] + "…" if len(metin) > 80 else metin
            bildirim(f"SELECT {u(alici)}::bigint", "NEW_MESSAGE", q(f"{KISILER[gonderen][0]} size bir mesaj gönderdi"), q(kisa),
                     f":m_{s}_{i}_id", f"'/messages/' || {u(gonderen)}", gun, oku)

    # Şikâyetler: tüm adminlere ve site yöneticisine bildirim
    for n, (tur, hedef, eden, gun, metin, cozum) in enumerate(SIKAYETLER):
        sahibi = icerik = None
        if tur == "COMMENT":
            film, sahibi, icerik = yorumlar[hedef]
            hedef_id, baglanti = f":y_{hedef}_id", f"'/movies/' || :f_{film}_id"
        elif tur == "MESSAGE":
            s, i = hedef
            kim, icerik = SOHBETLER[s][3][i]
            sahibi = SOHBETLER[s][kim]
            assert SOHBETLER[s][1 - kim] == eden, "özel mesajı yalnız alıcısı şikâyet edebilir"
            hedef_id, baglanti = f":m_{s}_{i}_id", "NULL"
        else:
            hedef_id, baglanti = f":f_{hedef}_id", f"'/movies/' || :f_{hedef}_id"
        onizleme = q(icerik[:100]) if icerik else f"(SELECT title FROM video WHERE id = {hedef_id})"
        sahip = u(sahibi) if sahibi else "NULL"
        eposta = f"{eden}@{ALAN}"
        coz = f"{u(cozum[0])}, {q(cozum[0] + '@' + ALAN)}, {q(cozum[1])}, {once(gun - .7)}" if cozum else "NULL, NULL, NULL, NULL"
        sql_id(f"s_{n}", "INSERT INTO report(reporter_id, reporter_email, type, target_id, target_preview, link, reported_user_id, message, status, created_at, "
               "resolved_by_id, resolved_by_email, response_message, resolved_at) VALUES "
               f"({u(eden)}, {q(eposta)}, {q(tur)}, {hedef_id}, {onizleme}, {baglanti}, {sahip}, {q(metin)}, {q('RESOLVED' if cozum else 'PENDING')}, {once(gun)}, {coz}) RETURNING id")
        ad = TUR_ADI[tur]
        govde = f"{q(eposta + ' tarafından bildirim.')} || E'\\n' || {q(ad + ': ')} || '\"' || left({onizleme}, 80) || E'\"\\nMesaj: ' || {q(metin[:150])}"
        bildirim("SELECT id FROM users WHERE role IN ('ADMIN', 'SUPERADMIN')", "REPORT_NEW", q(ad + " Bildirimi"), govde,
                 f":s_{n}_id", f"'/users/' || {sahip}" if tur == "MESSAGE" else baglanti, gun, bool(cozum))
        if cozum:
            bildirim(f"SELECT {u(eden)}::bigint", "REPORT_RESOLVED", q("Bildiriminiz Yanıtlandı"),
                     f"'\"' || {onizleme} || " + q(f'" hakkındaki {ad.lower()} bildiriminiz incelendi. Yanıt: {cozum[1]}'),
                     f":s_{n}_id", "NULL", gun - .7)
    bildirim(f"SELECT {u('derya')}::bigint", "COMMENT_SPOILER", q("Yorumun spoiler içeriyor"),
             "'\"' || (SELECT title FROM video WHERE id = :f_zindan_id) || "
             + q('" filmine yazdığın "' + yorumlar["spoiler"][2][:60] + '…" yorumu bir yönetici tarafından spoiler olarak işaretlendi ve diğer kullanıcılara '
                 'bulanık gösteriliyor. Lütfen yorumlarında filmin önemli olaylarını açık etmemeye dikkat et.'),
             ":y_spoiler_id", "'/movies/' || :f_zindan_id", 10.3)

    # Destek talepleri: yalnızca kategoriye bakan ekibe bildirim
    for n, (kat, kisi, gun, konu, satirlar, kapali) in enumerate(TALEPLER):
        adim = min(gun / (len(satirlar) + 1), .6)
        zaman = [gun - i * adim for i in range(len(satirlar))]
        sorumlu = next((a for a, _ in satirlar if a), None)
        durum = "CLOSED" if kapali else "ANSWERED" if satirlar[-1][0] else "OPEN"
        sql_id(f"t_{n}", "INSERT INTO support_tickets(user_id, category, subject, status, assigned_staff_id, user_unread, created_at, last_message_at, closed_at) VALUES "
               f"({u(kisi)}, {q(kat)}, {q(konu)}, {q(durum)}, {u(sorumlu) if sorumlu else 'NULL'}, {str(durum == 'ANSWERED').lower()}, {once(gun)}, {once(zaman[-1])}, "
               f"{once(zaman[-1] - .1) if kapali else 'NULL'}) RETURNING id")
        ekip = ("SELECT DISTINCT us.user_id FROM user_staff_roles us JOIN staff_roles sr ON sr.id = us.role_id "
                f"WHERE ',' || sr.categories || ',' LIKE '%,{kat},%' AND us.user_id <> {u(kisi)}")
        ilgili, admin_link, uye_link = f":t_{n}_id", f"'/admin/support/' || :t_{n}_id", f"'/support/' || :t_{n}_id"
        kim_konu = q(f"{KISILER[kisi][0]}: {konu}")
        for i, (admin, metin) in enumerate(satirlar):
            sql("INSERT INTO support_ticket_messages(ticket_id, sender_id, from_staff, content, created_at) VALUES "
                f"({ilgili}, {u(admin or kisi)}, {str(bool(admin)).lower()}, {q(metin)}, {once(zaman[i])})")
            bakildi = kapali or any(a for a, _ in satirlar[i + 1:])
            if i == 0:
                bildirim(ekip, "SUPPORT", q("Yeni destek talebi: " + KATEGORI_ADI[kat]), kim_konu, ilgili, admin_link, zaman[i], bakildi)
            elif admin:
                bildirim(f"SELECT {u(kisi)}::bigint", "SUPPORT_REPLY", q("Destek talebiniz yanıtlandı"), q(konu), ilgili, uye_link, zaman[i],
                         i < len(satirlar) - 1)
            else:
                bildirim(f"SELECT {u(sorumlu)}::bigint", "SUPPORT", q("Destek talebine yeni mesaj"), kim_konu, ilgili, admin_link, zaman[i], bakildi)


def sil():
    cikti.append("SET client_min_messages = warning;")
    cikti.append(f"CREATE TEMP TABLE o AS SELECT id FROM users WHERE email LIKE '%@{ALAN}';")
    o = "(SELECT id FROM o)"
    cikti.append(f"CREATE TEMP TABLE oy AS WITH RECURSIVE a AS (SELECT id FROM video_comments WHERE user_id IN {o} "
                 "UNION SELECT c.id FROM video_comments c JOIN a ON c.parent_id = a.id) SELECT id FROM a;")
    cikti.append(f"CREATE TEMP TABLE ot AS SELECT id FROM support_tickets WHERE user_id IN {o};")
    cikti.append(f"CREATE TEMP TABLE os AS SELECT id FROM report WHERE reporter_id IN {o};")
    # Gerçek kullanıcılara giden bildirimler de (ör. site yöneticisine gelen şikâyetler) kalkar.
    sql(f"DELETE FROM notification WHERE user_id IN {o} OR (type LIKE 'REPORT%' AND related_id IN (SELECT id FROM os)) "
        "OR (type LIKE 'SUPPORT%' AND related_id IN (SELECT id FROM ot)) "
        f"OR (type = 'NEW_MESSAGE' AND related_id IN (SELECT id FROM messages WHERE sender_id IN {o}))")
    sql("DELETE FROM report WHERE id IN (SELECT id FROM os)")
    sql("DELETE FROM support_ticket_messages WHERE ticket_id IN (SELECT id FROM ot)")
    sql("DELETE FROM support_tickets WHERE id IN (SELECT id FROM ot)")
    sql(f"DELETE FROM messages WHERE sender_id IN {o} OR receiver_id IN {o}")
    sql(f"DELETE FROM comment_likes WHERE user_id IN {o} OR comment_id IN (SELECT id FROM oy)")
    sql("DELETE FROM video_comments WHERE id IN (SELECT id FROM oy)")
    sql(f"DELETE FROM user_blocks WHERE blocker_id IN {o} OR blocked_id IN {o}")
    sql(f"DELETE FROM banned_ips WHERE sanction_id IN (SELECT id FROM user_sanctions WHERE user_id IN {o})")
    for tablo in ("video_ratings", "video_likes", "video_progress", "video_watch_time", "watch_history", "watchlist_items",
                  "must_watch", "quest_baselines", "user_tags", "user_sanctions", "login_history", "password_history",
                  "password_reset_token", "email_verification_token", "staff_support_categories", "user_staff_roles"):
        sql(f"DELETE FROM {tablo} WHERE user_id IN {o}")
    sql(f"DELETE FROM users WHERE id IN {o}")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8", newline="\n")
    if sys.argv[1:] == ["sil"]:
        sil()
    elif len(sys.argv) == 3 and sys.argv[1] == "ekle" and len(sys.argv[2]) >= 6:
        ekle(sys.argv[2])
    else:
        sys.exit(__doc__)
    print("\n".join(cikti))
