package fr.philosophes.philosophe;

public class Evenement {

    private int idPhilosophe;
    private String type;
    private int horloge;

    // Constructeur vide nécessaire pour la conversion en JSON.
    public Evenement() {
    }

    // Crée un événement avec l'id du philosophe, son type et la valeur de l'horloge.
    public Evenement(int idPhilosophe, String type, int horloge) {
        this.idPhilosophe = idPhilosophe;
        this.type = type;
        this.horloge = horloge;
    }

    public int getIdPhilosophe() {
        return idPhilosophe;
    }

    public void setIdPhilosophe(int idPhilosophe) {
        this.idPhilosophe = idPhilosophe;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public int getHorloge() {
        return horloge;
    }

    public void setHorloge(int horloge) {
        this.horloge = horloge;
    }
}
