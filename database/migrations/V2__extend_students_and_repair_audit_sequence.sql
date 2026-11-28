-- StudentRepository reads and writes these optional profile fields.
-- Keep this migration additive so existing student data remains intact.
ALTER TABLE students
    ADD COLUMN IF NOT EXISTS btech_year VARCHAR(30),
    ADD COLUMN IF NOT EXISTS caste VARCHAR(30),
    ADD COLUMN IF NOT EXISTS gender VARCHAR(30),
    ADD COLUMN IF NOT EXISTS annual_family_income NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS quota VARCHAR(30);

-- Existing audit rows may have been inserted before the sequence was used.
-- Align the generated ID with the current maximum to prevent duplicate-key errors.
SELECT setval(
    pg_get_serial_sequence('public.audit_logs', 'audit_id'),
    GREATEST(COALESCE((SELECT MAX(audit_id) FROM public.audit_logs), 0), 1),
    COALESCE((SELECT MAX(audit_id) FROM public.audit_logs), 0) > 0
);
