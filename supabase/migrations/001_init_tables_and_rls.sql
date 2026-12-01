-- Tables
CREATE TABLE user_profiles (
  user_id UUID PRIMARY KEY DEFAULT auth.uid(),
  CONSTRAINT fk_user_id
    FOREIGN KEY (user_id)
    REFERENCES auth.users(id)
    ON DELETE CASCADE,
  name VARCHAR(20),
  birthday DATE,
  height NUMERIC(5,2),
  current_goal VARCHAR(4),
  activity_multiplier NUMERIC(3,2),
  timezone VARCHAR(20)
);

CREATE TABLE weight_logs (
  weight_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  user_id UUID NOT NULL DEFAULT auth.uid(),
  weight_value NUMERIC(5,2) NOT NULL,
  date_recorded DATE NOT NULL,
  CONSTRAINT fk_weight_user
    FOREIGN KEY (user_id)
    REFERENCES auth.users(id)
    ON DELETE CASCADE,
  CONSTRAINT unique_user_date
    UNIQUE (user_id, date_recorded)
);

CREATE TABLE target_macros (
  target_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  user_id UUID NOT NULL DEFAULT auth.uid(),
  CONSTRAINT fk_target_user_id
    FOREIGN KEY (user_id)
    REFERENCES auth.users(id)
    ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  calories NUMERIC NOT NULL,
  protein NUMERIC NOT NULL,
  carbs NUMERIC NOT NULL,
  fats NUMERIC NOT NULL
);

CREATE TABLE meals (
  meal_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  user_id UUID NOT NULL DEFAULT auth.uid(),
  CONSTRAINT fk_meal_user_id
    FOREIGN KEY (user_id)
    REFERENCES auth.users(id)
    ON DELETE CASCADE,
  title VARCHAR(100) NOT NULL,
  type VARCHAR(9) NOT NULL CHECK (type IN ('breakfast', 'lunch', 'snack', 'dinner')),
  calories NUMERIC NOT NULL,
  protein NUMERIC NOT NULL,
  carbs NUMERIC NOT NULL,
  fats NUMERIC NOT NULL,
  logged_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- RLS Policies
ALTER TABLE user_profiles ENABLE ROW LEVEL SECURITY;

CREATE POLICY "select_own_user_profiles" ON user_profiles FOR SELECT USING (user_id = auth.uid());
CREATE POLICY "insert_own_user_profiles" ON user_profiles FOR INSERT WITH CHECK (user_id = auth.uid());
CREATE POLICY "update_own_user_profiles" ON user_profiles FOR UPDATE USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());
CREATE POLICY "delete_own_user_profiles" ON user_profiles FOR DELETE USING (user_id = auth.uid());

ALTER TABLE weight_logs ENABLE ROW LEVEL SECURITY;

CREATE POLICY "select_own_weight_logs" ON weight_logs FOR SELECT USING (user_id = auth.uid());
CREATE POLICY "insert_own_weight_logs" ON weight_logs FOR INSERT WITH CHECK (user_id = auth.uid());
CREATE POLICY "update_own_weight_logs" ON weight_logs FOR UPDATE USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());
CREATE POLICY "delete_own_weight_logs" ON weight_logs FOR DELETE USING (user_id = auth.uid());

ALTER TABLE target_macros ENABLE ROW LEVEL SECURITY;

CREATE POLICY "select_own_target_macros" ON target_macros FOR SELECT USING (user_id = auth.uid());
CREATE POLICY "insert_own_target_macros" ON target_macros FOR INSERT WITH CHECK (user_id = auth.uid());
CREATE POLICY "update_own_target_macros" ON target_macros FOR UPDATE USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());
CREATE POLICY "delete_own_target_macros" ON target_macros FOR DELETE USING (user_id = auth.uid());

ALTER TABLE meals ENABLE ROW LEVEL SECURITY;

CREATE POLICY "select_own_meals" ON meals FOR SELECT USING (user_id = auth.uid());
CREATE POLICY "insert_own_meals" ON meals FOR INSERT WITH CHECK (user_id = auth.uid());
CREATE POLICY "update_own_meals" ON meals FOR UPDATE USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());
CREATE POLICY "delete_own_meals" ON meals FOR DELETE USING (user_id = auth.uid());
