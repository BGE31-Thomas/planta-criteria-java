-- Chaque série doit appartenir à un utilisateur
ALTER TABLE serie
    ALTER COLUMN user_id SET NOT NULL;


-- Une plante ne peut apparaître qu'une fois par collection
ALTER TABLE observation
    ADD CONSTRAINT uq_observation_serie_plante
    UNIQUE (serie_id, plante_id);


-- Un critère ne peut apparaître qu'une fois par observation
ALTER TABLE observation_critere
    ADD CONSTRAINT uq_observation_critere
    UNIQUE (observation_id, critere_id);


-- Un fichier ne peut être référencé par plusieurs images
ALTER TABLE image
    ADD CONSTRAINT uq_image_chemin
    UNIQUE (chemin);


-- Une image doit être associée à un seul type de critère
ALTER TABLE image
    ADD CONSTRAINT ck_image_single_association
    CHECK (
        (
            critere_id IS NOT NULL
            AND observation_critere_id IS NULL
        )
        OR
        (
            critere_id IS NULL
            AND observation_critere_id IS NOT NULL
        )
    );