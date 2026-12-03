package com.flashlearn.app;

public class Flashcard {
    public int id;
    public int deckId;
    public String question;
    public String answer;
    public boolean known;

    public Flashcard(int id, int deckId, String question, String answer, boolean known) {
        this.id = id;
        this.deckId = deckId;
        this.question = question;
        this.answer = answer;
        this.known = known;
    }
}