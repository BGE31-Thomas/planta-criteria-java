-- Transformer les anciens jetons en empreintes SHA-256
UPDATE public.users
SET verification_token = encode(
    sha256(
        convert_to(verification_token, 'UTF8')
    ),
    'hex'
)
WHERE verification_token IS NOT NULL;

-- Interdire les futurs jetons enregistrés sous une forme
-- différente d'une empreinte SHA-256 hexadécimale

ALTER TABLE public.users
ADD CONSTRAINT ck_users_verification_token_hash
CHECK (
    verification_token IS NULL
    OR verification_token ~ '^[0-9a-f]{64}$'
);