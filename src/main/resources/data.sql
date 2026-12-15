-- Başlangıç (seed) verileri: Video tablosu
-- ddl-auto=update olduğu için tablo yoksa Hibernate oluşturur
-- createdAt = Instant → PostgreSQL NOW()

INSERT INTO video (title, description, genre, rating, release_date, created_at)
VALUES
  ('The Matrix', 'A hacker discovers the nature of reality.', 'Action', 8.7, '1999-03-31', NOW()),
  ('Inception', 'Dreams within dreams.', 'Sci-Fi', 8.8, '2010-07-16', NOW()),
  ('Interstellar', 'A journey beyond the stars.', 'Sci-Fi', 8.6, '2014-11-07', NOW()),
  ('The Godfather', 'Mafia family drama.', 'Drama', 9.2, '1972-03-24', NOW()),
  ('Fight Club', 'An underground fight club.', 'Drama', 8.8, '1999-10-15', NOW());
