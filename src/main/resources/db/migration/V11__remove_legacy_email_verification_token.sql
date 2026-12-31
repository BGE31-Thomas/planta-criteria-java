-- Empêcher toute modification concurrente de l'ancienne table

LOCK TABLE public.email_verification_token
IN ACCESS EXCLUSIVE MODE;

-- Vérifier qu'aucune donnée ne sera perdue

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM public.email_verification_token
    ) THEN
        RAISE EXCEPTION
            'La table email_verification_token contient encore des données';
    END IF;
END $$;

-- Supprimer uniquement l'ancienne table

DROP TABLE public.email_verification_token RESTRICT;