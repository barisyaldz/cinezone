"""Seviyeli görevler ve unvanlar ekler, bunları BÜTÜN kullanıcılara dağıtır.

Bu betik veritabanına bağlanmaz, yalnızca SQL üretir. Kullanım (Git Bash, proje kökünden):

  Ekle: python scripts/ornek_unvan.py ekle | docker exec -i justwatch-db psql -q -v ON_ERROR_STOP=1 --single-transaction -U jwuser -d justwatch
  Sil : python scripts/ornek_unvan.py sil  | docker exec -i justwatch-db psql -q -v ON_ERROR_STOP=1 --single-transaction -U jwuser -d justwatch

Görev unvanları hak edilerek verilir: her kullanıcının ilerlemesi QuestService.measure ile aynı
kurallarla ölçülür ve ulaştığı bütün düzeylerin unvanları yazılır. Başlangıç değeri (baseline)
yazılmadığı için görevlerden önceki etkinlik de sayılır. Ekip düzeyleri ve özel unvanlar ise
yönetici tarafından atanmış gibi eklenir; yöneticilerin izleme etkinliği olmadığı için onların
düzeyi ekip unvanıdır. Bildirim gönderilmez.

"sil" aşağıdaki adları taşıyan görev ve unvanları, kimde olurlarsa olsunlar kaldırır.
"""
import sys

# (başlık, açıklama, tür, renk, [(hedef, unvan, simge), ...])
GOREVLER = [
    ("Film Maratonu", "Filmlerin en az yarısını izleyerek düzey atla.", "FILMS_WATCHED", "#7928ca",
     [(1, "İlk Bilet", "🎟️"), (10, "Koltuk Müdavimi", "💺"), (15, "Film Kurdu", "🐺"),
      (25, "Sinefil", "🎬"), (50, "Beyaz Perde Efsanesi", "🏆")]),
    ("Ekran Başında", "İzlediğin her saat seni bir sonraki düzeye yaklaştırır.", "WATCH_HOURS", "#3b82f6",
     [(5, "Isınma Turu", "⏱️"), (25, "Maratoncu", "🏃"), (35, "Uykusuz İzleyici", "🌙"),
      (50, "Zaman Bükücü", "⌛"), (100, "Yüz Saat Kulübü", "💯")]),
    ("Söz Sende", "İzlediğin filmler hakkında yorum yaz.", "COMMENT_COUNT", "#10b981",
     [(1, "İlk Söz", "💬"), (3, "Yorumcu", "✍️"), (4, "Köşe Yazarı", "📝"),
      (10, "Eleştirmen", "🧐"), (25, "Usta Kalem", "🖋️")]),
    ("Puan Jürisi", "İzlediğin filmleri puanla.", "RATING_COUNT", "#f59e0b",
     [(5, "Çaylak Jüri", "⭐"), (10, "Jüri Üyesi", "🌟"), (14, "Kıdemli Jüri", "🎖️"),
      (25, "Jüri Başkanı", "⚖️"), (50, "Altın Terazi", "🥇")]),
    ("Kalp Dağıtan", "Sevdiğin filmleri beğen.", "LIKE_COUNT", "#e94560",
     [(5, "Sıcak Kalp", "❤️"), (8, "Film Âşığı", "💘"), (10, "Kalp Hırsızı", "💖"),
      (25, "Sonsuz Sevgi", "💞"), (50, "Gönül Elçisi", "🕊️")]),
    ("Tavsiye Listesi", "Herkesin izlemesi gerektiğini düşündüğün filmleri Mutlaka İzle listene ekle.", "MUST_WATCH_COUNT", "#06b6d4",
     [(1, "Tavsiyeci", "📌"), (3, "Film Rehberi", "🧭"), (5, "Liste Ustası", "📚"), (10, "Küratör", "🗂️")]),
    ("Sohbet Ustası", "Diğer üyelerle karşılıklı sohbet et.", "MESSAGE_PARTNERS", "#84cc16",
     [(1, "Selam Veren", "👋"), (2, "Sohbet Arkadaşı", "🤝"), (5, "Sosyal Kelebek", "🦋"), (10, "Topluluk Yıldızı", "🌠")]),
]

# Yöneticilere kıdeme göre: (unvan, açıklama, simge, renk); sonuncusu yalnız site yöneticisinin.
EKIP = [
    ("Ekip Üyesi", "Yönetim ekibinin yeni üyesi. Ekip düzeyi 1/4", "🛡️", "#a78bfa"),
    ("Kıdemli Ekip Üyesi", "Yönetim ekibinin deneyimli üyesi. Ekip düzeyi 2/4", "🔰", "#8b5cf6"),
    ("Ekip Sorumlusu", "Yönetim ekibinin en eski üyelerinden. Ekip düzeyi 3/4", "🏅", "#7c3aed"),
    ("Site Kurucusu", "CineZone'u kuran ve yöneten kişi. Ekip düzeyi 4/4", "👑", "#f59e0b"),
]

# Herkese sırayla ikişer tane dağıtılan özel unvanlar.
OZEL = [
    ("Gece Kuşu", "Filmleri gece yarısından sonra izler.", "🦉", "#6366f1"),
    ("Patlamış Mısır Ustası", "Film başlamadan mısırı hazırdır.", "🍿", "#f97316"),
    ("Yerli Sinema Sevdalısı", "Türk sinemasının sadık izleyicisi.", "🎞️", "#e94560"),
    ("Sahne Dedektifi", "Hiçbir ayrıntıyı kaçırmaz.", "🕵️", "#0ea5e9"),
    ("Spoiler Savar", "Filmin sonunu asla söylemez.", "🤐", "#10b981"),
    ("Klasik Tutkunu", "Eski filmlerin değerini bilir.", "📽️", "#b45309"),
    ("Uzay Yolcusu", "Bilim kurgu filmlerinin müdavimi.", "🚀", "#3b82f6"),
    ("Korkusuz İzleyici", "Korku filmini ışıkları kapatıp izler.", "👻", "#64748b"),
    ("Mendil Taşıyan", "Duygusal sahnelere hazırlıklıdır.", "🥹", "#ec4899"),
    ("Film Müziği Avcısı", "Jenerik bitmeden salondan çıkmaz.", "🎧", "#14b8a6"),
    ("Kahkaha Makinesi", "Komedi filmlerinin en iyi seyircisi.", "😂", "#eab308"),
]

cikti = []


def q(metin):
    return "NULL" if metin is None else "'" + metin.replace("'", "''") + "'"


def adlar(liste):
    return "(" + ", ".join(q(a) for a in liste) + ")"


def unvan_ekle(ad, aciklama, simge, renk):
    assert len(ad) <= 40 and len(aciklama) <= 200 and len(simge) <= 16, ad
    cikti.append(f"INSERT INTO tags(name, description, icon, color, created_at, created_by) VALUES ({q(ad)}, {q(aciklama)}, {q(simge)}, {q(renk)}, now(), (SELECT id FROM yonetici));")


def ekle():
    cikti.append("SET TIME ZONE 'Europe/Istanbul';")
    cikti.append("SET client_min_messages = warning;")
    cikti.append("CREATE TEMP TABLE yonetici AS SELECT min(id) AS id FROM users WHERE role = 'SUPERADMIN';")

    for baslik, aciklama, tur, renk, duzeyler in GOREVLER:
        hedefler = [d[0] for d in duzeyler]
        assert hedefler == sorted(set(hedefler)), baslik
        cikti.append("INSERT INTO quests(active, announced_at, created_at, created_by, description, target, title, type) VALUES "
                     f"(true, now(), now(), (SELECT id FROM yonetici), {q(aciklama)}, {hedefler[-1]}, {q(baslik)}, {q(tur)}) RETURNING id \\gset g_")
        for n, (hedef, unvan, simge) in enumerate(duzeyler, 1):
            unvan_ekle(unvan, f"{baslik} görevi, düzey {n}/{len(duzeyler)}", simge, renk)
            cikti.append("INSERT INTO quest_levels(quest_id, level_no, target, reward_tag_id) VALUES "
                         f"(:g_id, {n}, {hedef}, (SELECT id FROM tags WHERE name = {q(unvan)}));")
    for satir in EKIP + OZEL:
        unvan_ekle(*satir)

    # QuestService.measure ile aynı ölçüler
    cikti.append("""CREATE TEMP TABLE olcu AS
SELECT u.id AS user_id, t.type, t.deger FROM users u CROSS JOIN LATERAL (VALUES
  ('FILMS_WATCHED', (SELECT count(*) FROM video_watch_time w JOIN video v ON v.id = w.video_id
     WHERE w.user_id = u.id AND v.duration_minutes IS NOT NULL AND w.watched_seconds * 2 >= v.duration_minutes * 60)),
  ('WATCH_HOURS', (SELECT coalesce(sum(w.watched_seconds), 0)::bigint / 3600 FROM video_watch_time w WHERE w.user_id = u.id)),
  ('COMMENT_COUNT', (SELECT count(*) FROM video_comments c WHERE c.user_id = u.id AND c.parent_id IS NULL AND c.low_quality IS NOT TRUE)),
  ('RATING_COUNT', (SELECT count(*) FROM video_ratings r WHERE r.user_id = u.id)),
  ('LIKE_COUNT', (SELECT count(*) FROM video_likes l WHERE l.user_id = u.id)),
  ('MUST_WATCH_COUNT', (SELECT count(*) FROM must_watch m WHERE m.user_id = u.id)),
  ('MESSAGE_PARTNERS', (SELECT count(DISTINCT m.receiver_id) FROM messages m WHERE m.sender_id = u.id
     AND EXISTS (SELECT 1 FROM messages r WHERE r.sender_id = m.receiver_id AND r.receiver_id = u.id)
     AND NOT EXISTS (SELECT 1 FROM user_blocks b WHERE b.blocker_id = m.receiver_id AND b.blocked_id = u.id)))
) AS t(type, deger);""")
    basliklar = adlar(g[0] for g in GOREVLER)
    cikti.append("INSERT INTO user_tags(user_id, tag_id, assigned_at, equipped) "
                 "SELECT o.user_id, l.reward_tag_id, now() - (interval '1 hour' * (10 - l.level_no)), false "
                 "FROM olcu o JOIN quests g ON g.type = o.type JOIN quest_levels l ON l.quest_id = g.id "
                 f"WHERE g.title IN {basliklar} AND o.deger >= l.target;")

    def ata(secim):
        cikti.append("INSERT INTO user_tags(user_id, tag_id, assigned_at, assigned_by, equipped) "
                     f"SELECT s.user_id, t.id, now(), (SELECT id FROM yonetici), false FROM ({secim}) s JOIN tags t ON t.name = s.ad;")

    uye, kidemli, sorumlu, kurucu = (q(e[0]) for e in EKIP)
    # En eski yönetici sorumlu, sonraki ikisi kıdemli, kalanlar üye.
    ata(f"SELECT id AS user_id, CASE WHEN sira = 1 THEN {sorumlu} WHEN sira <= 3 THEN {kidemli} ELSE {uye} END AS ad "
        "FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS sira FROM users WHERE role = 'ADMIN') a")
    ata(f"SELECT id AS user_id, {kurucu} AS ad FROM users WHERE role = 'SUPERADMIN'")

    ozel = ", ".join(f"({i}, {q(o[0])})" for i, o in enumerate(OZEL))
    cikti.append("CREATE TEMP TABLE sirali AS SELECT id, role, (row_number() OVER (ORDER BY id) - 1)::int AS n FROM users;")
    for kayma in ("s.n", "s.n * 3 + 4 + s.n / " + str(len(OZEL))):
        cikti.append("INSERT INTO user_tags(user_id, tag_id, assigned_at, assigned_by, equipped) "
                     f"SELECT s.id, t.id, now(), (SELECT id FROM yonetici), false FROM sirali s JOIN (VALUES {ozel}) o(i, ad) ON o.i = ({kayma}) % {len(OZEL)} "
                     "JOIN tags t ON t.name = o.ad ON CONFLICT (user_id, tag_id) DO NOTHING;")

    # Adının yanında görünen unvan: yöneticide ekip düzeyi; üyelerde sırayla ya bir görevde
    # ulaştığı en yüksek düzey ya da özel unvan. Böylece yan yana gelen kişiler farklı görünür.
    cikti.append("""UPDATE user_tags SET equipped = true WHERE id IN (
  SELECT DISTINCT ON (s.id) ut.id FROM sirali s JOIN user_tags ut ON ut.user_id = s.id JOIN tags t ON t.id = ut.tag_id
  LEFT JOIN quest_levels l ON l.reward_tag_id = t.id LEFT JOIN quests g ON g.id = l.quest_id
  LEFT JOIN (VALUES %s) sg(k, baslik) ON sg.baslik = g.title
  ORDER BY s.id, (t.name IN %s) DESC, (sg.k IS NOT DISTINCT FROM nullif(s.n %% %d, %d)) DESC, l.level_no DESC NULLS LAST, t.id);""" % (
        ", ".join(f"({i}, {q(g[0])})" for i, g in enumerate(GOREVLER)), adlar(e[0] for e in EKIP), len(GOREVLER) + 1, len(GOREVLER)))


def sil():
    unvanlar = [d[1] for g in GOREVLER for d in g[4]] + [s[0] for s in EKIP + OZEL]
    cikti.append("SET client_min_messages = warning;")
    cikti.append(f"CREATE TEMP TABLE su AS SELECT id FROM tags WHERE name IN {adlar(unvanlar)};")
    cikti.append(f"CREATE TEMP TABLE sg AS SELECT id FROM quests WHERE title IN {adlar(g[0] for g in GOREVLER)};")
    cikti.append("DELETE FROM notification WHERE (type = 'TAG_ASSIGNED' AND related_id IN (SELECT id FROM su)) OR (type = 'NEW_QUEST' AND related_id IN (SELECT id FROM sg));")
    cikti.append("DELETE FROM user_tags WHERE tag_id IN (SELECT id FROM su);")
    cikti.append("DELETE FROM quest_baselines WHERE quest_id IN (SELECT id FROM sg);")
    cikti.append("DELETE FROM quest_levels WHERE quest_id IN (SELECT id FROM sg);")
    cikti.append("UPDATE quest_levels SET reward_tag_id = NULL WHERE reward_tag_id IN (SELECT id FROM su);")
    cikti.append("DELETE FROM quests WHERE id IN (SELECT id FROM sg);")
    cikti.append("DELETE FROM tags WHERE id IN (SELECT id FROM su);")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8", newline="\n")
    if sys.argv[1:] == ["ekle"]:
        ekle()
    elif sys.argv[1:] == ["sil"]:
        sil()
    else:
        sys.exit(__doc__)
    print("\n".join(cikti))
