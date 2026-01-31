-- Seed initial label taxonomy
INSERT INTO label(key, display_name, category) VALUES
 ('mood.calm','Calm','mood'),
 ('mood.inspired','Inspired','mood'),
 ('mood.focused','Focused','mood'),
 ('mood.somber','Somber','mood'),
 ('mood.joyful','Joyful','mood'),
 ('topic.resilience','Resilience','topic'),
 ('topic.love','Love','topic'),
 ('topic.mindfulness','Mindfulness','topic'),
 ('tone.minimalist','Minimalist','tone'),
 ('tone.poetic','Poetic','tone'),
 ('tone.didactic','Didactic','tone'),
 ('tone.aphoristic','Aphoristic','tone'),
 ('style.philosophical','Philosophical','style'),
 ('style.practical','Practical','style')
ON CONFLICT (key, category) DO NOTHING;

