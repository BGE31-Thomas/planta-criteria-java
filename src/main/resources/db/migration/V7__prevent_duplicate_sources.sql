CREATE UNIQUE INDEX uq_source_titre_auteur_annee
ON source (
    LOWER(TRIM(titre)),
    LOWER(TRIM(auteur)),
    annee
);