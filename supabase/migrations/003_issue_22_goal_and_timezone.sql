-- convert old uppercase goal values
UPDATE public.user_profiles
SET current_goal = 'main'
WHERE upper(current_goal) = 'MAIN';

-- timezone ids can be longer than 20 characters
ALTER TABLE public.user_profiles
  ALTER COLUMN timezone TYPE varchar(40);

-- reject bad goal values from now on
ALTER TABLE public.user_profiles
  ADD CONSTRAINT user_profiles_current_goal_check
  CHECK (current_goal in ('cut', 'main', 'bulk'));
