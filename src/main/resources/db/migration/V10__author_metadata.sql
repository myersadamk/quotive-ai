-- Add author biographical metadata columns

ALTER TABLE author
ADD COLUMN bio TEXT,
ADD COLUMN birth_year INT,
ADD COLUMN death_year INT;

COMMENT ON COLUMN author.bio IS 'Brief biography or description of the author';
COMMENT ON COLUMN author.birth_year IS 'Year of birth (if known)';
COMMENT ON COLUMN author.death_year IS 'Year of death (if known)';

