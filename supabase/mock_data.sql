-- mock data for presentation and overall shape

-- user_profiles
INSERT INTO user_profiles (user_id, name, birthday, height, current_goal, activity_multiplier, timezone, gender)
VALUES ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Daniel Sbirna', '2004-07-11', 170, 'bulk', 1.72, 'Europe/Bucharest', 'M');

-- weight_logs
INSERT INTO weight_logs (user_id, weight_value, date_recorded)
SELECT '62c847dd-c3dd-44af-be86-0e313b0f67af',
  round((64.5 - (d * 0.082) + (random() - 0.5) * 0.6)::numeric, 2),
  (current_date - (45 - d))
FROM generate_series(0, 44) AS d;

-- target_macros
INSERT INTO target_macros (user_id, created_at, calories, protein, carbs, fats)
VALUES
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', now() - interval '45 days', 2400, 180, 220, 70),
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', now() - interval '20 days', 2250, 175, 195, 65);

-- meals
INSERT into meals (user_id, title, type, calories, protein, carbs, fats, logged_at)
VALUES
  -- day -2
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Greek yogurt with berries and granola', 'breakfast', 380, 28, 45, 9,  now() - interval '2 days' + interval '7 hours 45 minutes'),
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Grilled chicken burrito bowl', 'lunch',      620, 48, 62, 18, now() - interval '2 days' + interval '12 hours 30 minutes'),
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Protein shake and almonds', 'snack',         260, 24, 14, 12, now() - interval '2 days' + interval '16 hours'),
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Baked salmon, rice, broccoli', 'dinner',     590, 42, 48, 22, now() - interval '2 days' + interval '19 hours 15 minutes'),
  -- day -1
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Egg white omelet with spinach', 'breakfast', 320, 30, 12, 14, now() - interval '1 days' + interval '7 hours 30 minutes'),
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Turkey sandwich, side salad', 'lunch',        540, 38, 52, 16, now() - interval '1 days' + interval '12 hours 15 minutes'),
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Apple with peanut butter', 'snack',           210, 6,  24, 11, now() - interval '1 days' + interval '15 hours 45 minutes'),
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Lean beef stir-fry with rice', 'dinner',      610, 45, 55, 20, now() - interval '1 days' + interval '19 hours'),
  -- today
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Oatmeal with banana and whey', 'breakfast',   400, 32, 50, 8,  current_date + interval '7 hours 40 minutes'),
  ('62c847dd-c3dd-44af-be86-0e313b0f67af', 'Chicken Caesar wrap', 'lunch',                560, 40, 46, 22, current_date + interval '12 hours');
