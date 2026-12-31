package com.java.planta_criteria.source.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class SourceDto {

    private Integer id;
    @NotBlank
    @Size(max = 255)
    private String titre;

    @NotBlank
    @Size(max = 255)
    private String auteur;

    @NotNull
    @Min(1)
    @Max(9999)
    private Integer annee;
    
    public SourceDto() {
    }

    public SourceDto(Integer id, String titre, String auteur, Integer annee) {
        this.id = id;
        this.titre = titre;
        this.auteur = auteur;
        this.annee = annee;
    }

    public Integer getId() {
        return id;
    }
    public void setId(Integer id) {
        this.id = id;
    }
    public String getTitre() {
        return titre;
    }
    public void setTitre(String titre) {
        this.titre = titre;
    }
    public String getAuteur() {
        return auteur;
    }
    public void setAuteur(String auteur) {
        this.auteur = auteur;
    }
    public Integer getAnnee() {
        return annee;
    }
    public void setAnnee(Integer annee) {
        this.annee = annee;
    }

}
