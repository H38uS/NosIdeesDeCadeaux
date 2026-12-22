package com.mosioj.ideescadeaux.core.model.entities.text;

import com.google.gson.annotations.Expose;
import com.mosioj.ideescadeaux.core.utils.Escaper;

public abstract class EntityWithText {

    /** Le text tel que rentré par l'utilisateur. N'est pas échappé. */
    private String text;

    /** Le text échappé de l'utilisateur, converti en markdown. */
    @Expose
    protected String htmlText;

    /**
     * @return The idea text stored in DB, that will be presented to the browser.
     */
    public String getHtml() {
        return htmlText;
    }

    /**
     * @return The text displayed in textarea, with \n.
     */
    public String getText() {
        return text;
    }

    /**
     * @param text The raw text value.
     */
    public void setText(String text) {
        this.text = Escaper.transformSmileyToCode(Escaper.escapeIdeaText(text));
        this.htmlText = Escaper.interpreteMarkDown(text);
    }
}
