package com.mosioj.ideescadeaux.core.model.entities;

import com.google.gson.annotations.Expose;
import org.apache.commons.text.WordUtils;

import java.util.Objects;

public class Categorie {

    @Expose
    public String name;

    @Expose
    public String image;

    @Expose
    private String alt;

    @Expose
    private String title;

    public Categorie(String name, String image, String alt, String title) {
        this.name = name;
        this.image = image;
        this.alt = alt;
        this.title = title;
    }

    public String getName() {
        return name;
    }

    public String getImage() {
        return image;
    }

    public String getAlt() {
        return WordUtils.capitalize(alt);
    } // FIXME supprimer quand plus utilisé dans les jsp

    public String getTitle() {
        return title;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        return Objects.equals(name, ((Categorie) o).name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }
}