-- The opposite direction may not have been downloaded yet.
ALTER TABLE favorite_routes ADD COLUMN reverse_id TEXT;
ALTER TABLE favorite_routes ADD COLUMN reverse_direction TEXT;
