package fr.philosophes.moniteur;

public class Evenement {

    private int idPhilosophe;
    private String type;
    private int horloge;
    private long heureReception;

    // Constructeur vide nécessaire pour la conversion depuis le JSON.
    public Evenement() {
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

    public long getHeureReception() {
        return heureReception;
    }

    public void setHeureReception(long heureReception) {
        this.heureReception = heureReception;
    }
}
