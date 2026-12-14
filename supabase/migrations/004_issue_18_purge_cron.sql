CREATE EXTENSION IF NOT EXISTS pg_cron;
CREATE OR REPLACE FUNCTION public.purge_deleted_accounts()
RETURNS INTEGER
LANGUAGE plpgsql
SECURITY definer
SET search_path = public, auth
AS $$
DECLARE
  purged INTEGER;
BEGIN
  WITH due AS (
      SELECT user_id
      FROM public.user_profiles
      WHERE deletion_requested_at IS NOT null
        AND deletion_requested_at < now() - interval '30 days'
  ),
  removed AS (
    DELETE FROM auth.users
    WHERE id IN (SELECT user_id FROM due)
    returning 1
  )
  SELECT COUNT(*) INTO purged FROM removed;

  RETURN purged;
END;
$$;

REVOKE all ON FUNCTION public.purge_deleted_accounts() FROM public, anon, authenticated;

SELECT cron.schedule(
  'purge-deleted-accounts',
  '0 3 * * *',
  $$SELECT public.purge_deleted_accounts();$$
);
