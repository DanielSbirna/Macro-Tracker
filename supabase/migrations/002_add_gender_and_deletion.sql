ALTER TABLE public.user_profiles
  ADD COLUMN gender CHAR(1) NOT NULL CHECK (gender IN ('M', 'F')),
  ADD COLUMN deletion_requested_at TIMESTAMPTZ;
