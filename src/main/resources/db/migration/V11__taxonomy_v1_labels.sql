-- Taxonomy v1.0: Expand label catalog to 22 pillars
-- Full label set is maintained in taxonomy.yml and seeded by LabelSeeder at startup.
-- This migration seeds a representative subset to ensure database consistency.
-- ON CONFLICT DO NOTHING ensures idempotence with the LabelSeeder.

-- New pillars not in V5: era, medium, length, culture, intent, occasion, domain,
--                        complexity, energy, formality, perspective, relationship,
--                        timeframe, voice, sentiment, impact, season

-- Era pillar
INSERT INTO label(key, display_name, category) VALUES
    ('era.ancient', 'Ancient', 'era'),
    ('era.classical', 'Classical', 'era'),
    ('era.modern', 'Modern', 'era'),
    ('era.contemporary', 'Contemporary', 'era'),
    ('era.timeless', 'Timeless', 'era'),
    ('era.unknown', 'Unknown', 'era')
ON CONFLICT (key, category) DO NOTHING;

-- Medium pillar
INSERT INTO label(key, display_name, category) VALUES
    ('medium.literature', 'Literature', 'medium'),
    ('medium.speech', 'Speech', 'medium'),
    ('medium.poetry', 'Poetry', 'medium'),
    ('medium.scripture', 'Scripture', 'medium'),
    ('medium.proverb', 'Proverb', 'medium'),
    ('medium.unknown', 'Unknown', 'medium')
ON CONFLICT (key, category) DO NOTHING;

-- Length pillar
INSERT INTO label(key, display_name, category) VALUES
    ('length.tweetable', 'Tweetable', 'length'),
    ('length.short', 'Short', 'length'),
    ('length.medium', 'Medium', 'length'),
    ('length.long', 'Long', 'length'),
    ('length.unknown', 'Unknown', 'length')
ON CONFLICT (key, category) DO NOTHING;

-- Culture pillar
INSERT INTO label(key, display_name, category) VALUES
    ('culture.western', 'Western', 'culture'),
    ('culture.eastern', 'Eastern', 'culture'),
    ('culture.global', 'Global', 'culture'),
    ('culture.unknown', 'Unknown', 'culture')
ON CONFLICT (key, category) DO NOTHING;

-- Intent pillar
INSERT INTO label(key, display_name, category) VALUES
    ('intent.motivate', 'Motivate', 'intent'),
    ('intent.instruct', 'Instruct', 'intent'),
    ('intent.inspire', 'Inspire', 'intent'),
    ('intent.comfort', 'Comfort', 'intent'),
    ('intent.challenge', 'Challenge', 'intent'),
    ('intent.unknown', 'Unknown', 'intent')
ON CONFLICT (key, category) DO NOTHING;

-- Occasion pillar
INSERT INTO label(key, display_name, category) VALUES
    ('occasion.graduation', 'Graduation', 'occasion'),
    ('occasion.wedding', 'Wedding', 'occasion'),
    ('occasion.funeral', 'Funeral', 'occasion'),
    ('occasion.everyday', 'Everyday', 'occasion'),
    ('occasion.unknown', 'Unknown', 'occasion')
ON CONFLICT (key, category) DO NOTHING;

-- Domain pillar
INSERT INTO label(key, display_name, category) VALUES
    ('domain.business', 'Business', 'domain'),
    ('domain.philosophy', 'Philosophy', 'domain'),
    ('domain.spirituality', 'Spirituality', 'domain'),
    ('domain.science', 'Science', 'domain'),
    ('domain.art', 'Art', 'domain'),
    ('domain.unknown', 'Unknown', 'domain')
ON CONFLICT (key, category) DO NOTHING;

-- Complexity pillar
INSERT INTO label(key, display_name, category) VALUES
    ('complexity.simple', 'Simple', 'complexity'),
    ('complexity.moderate', 'Moderate', 'complexity'),
    ('complexity.profound', 'Profound', 'complexity'),
    ('complexity.unknown', 'Unknown', 'complexity')
ON CONFLICT (key, category) DO NOTHING;

-- Energy pillar
INSERT INTO label(key, display_name, category) VALUES
    ('energy.high', 'High', 'energy'),
    ('energy.low', 'Low', 'energy'),
    ('energy.balanced', 'Balanced', 'energy'),
    ('energy.unknown', 'Unknown', 'energy')
ON CONFLICT (key, category) DO NOTHING;

-- Formality pillar
INSERT INTO label(key, display_name, category) VALUES
    ('formality.formal', 'Formal', 'formality'),
    ('formality.informal', 'Informal', 'formality'),
    ('formality.conversational', 'Conversational', 'formality'),
    ('formality.unknown', 'Unknown', 'formality')
ON CONFLICT (key, category) DO NOTHING;

-- Perspective pillar
INSERT INTO label(key, display_name, category) VALUES
    ('perspective.personal', 'Personal', 'perspective'),
    ('perspective.universal', 'Universal', 'perspective'),
    ('perspective.advisory', 'Advisory', 'perspective'),
    ('perspective.unknown', 'Unknown', 'perspective')
ON CONFLICT (key, category) DO NOTHING;

-- Relationship pillar
INSERT INTO label(key, display_name, category) VALUES
    ('relationship.self', 'Self', 'relationship'),
    ('relationship.others', 'Others', 'relationship'),
    ('relationship.world', 'World', 'relationship'),
    ('relationship.humanity', 'Humanity', 'relationship'),
    ('relationship.unknown', 'Unknown', 'relationship')
ON CONFLICT (key, category) DO NOTHING;

-- Timeframe pillar
INSERT INTO label(key, display_name, category) VALUES
    ('timeframe.past', 'Past', 'timeframe'),
    ('timeframe.present', 'Present', 'timeframe'),
    ('timeframe.future', 'Future', 'timeframe'),
    ('timeframe.eternal', 'Eternal', 'timeframe'),
    ('timeframe.timeless', 'Timeless', 'timeframe'),
    ('timeframe.unknown', 'Unknown', 'timeframe')
ON CONFLICT (key, category) DO NOTHING;

-- Voice pillar
INSERT INTO label(key, display_name, category) VALUES
    ('voice.authoritative', 'Authoritative', 'voice'),
    ('voice.humble', 'Humble', 'voice'),
    ('voice.questioning', 'Questioning', 'voice'),
    ('voice.confident', 'Confident', 'voice'),
    ('voice.unknown', 'Unknown', 'voice')
ON CONFLICT (key, category) DO NOTHING;

-- Sentiment pillar
INSERT INTO label(key, display_name, category) VALUES
    ('sentiment.positive', 'Positive', 'sentiment'),
    ('sentiment.negative', 'Negative', 'sentiment'),
    ('sentiment.neutral', 'Neutral', 'sentiment'),
    ('sentiment.mixed', 'Mixed', 'sentiment'),
    ('sentiment.unknown', 'Unknown', 'sentiment')
ON CONFLICT (key, category) DO NOTHING;

-- Impact pillar
INSERT INTO label(key, display_name, category) VALUES
    ('impact.inspiring', 'Inspiring', 'impact'),
    ('impact.comforting', 'Comforting', 'impact'),
    ('impact.challenging', 'Challenging', 'impact'),
    ('impact.calming', 'Calming', 'impact'),
    ('impact.transformative', 'Transformative', 'impact'),
    ('impact.unknown', 'Unknown', 'impact')
ON CONFLICT (key, category) DO NOTHING;

-- Season pillar
INSERT INTO label(key, display_name, category) VALUES
    ('season.spring', 'Spring', 'season'),
    ('season.summer', 'Summer', 'season'),
    ('season.autumn', 'Autumn', 'season'),
    ('season.winter', 'Winter', 'season'),
    ('season.anytime', 'Anytime', 'season'),
    ('season.unknown', 'Unknown', 'season')
ON CONFLICT (key, category) DO NOTHING;

-- Expand existing pillars with 'unknown' fallback if not present
INSERT INTO label(key, display_name, category) VALUES
    ('mood.unknown', 'Unknown', 'mood'),
    ('tone.unknown', 'Unknown', 'tone'),
    ('topic.unknown', 'Unknown', 'topic'),
    ('style.unknown', 'Unknown', 'style'),
    ('audience.unknown', 'Unknown', 'audience')
ON CONFLICT (key, category) DO NOTHING;

-- Note: Full label catalog is maintained in taxonomy.yml (src/main/resources/taxonomy.yml)
-- and synchronized at application startup by LabelSeeder.
-- This migration provides database-level consistency for migration-only deployments.
