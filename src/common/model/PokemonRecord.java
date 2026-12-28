package common.model;

public final class PokemonRecord {

    private final int uid;
    private final int speciesNum;
    private int exp;

    public PokemonRecord(int uid, int speciesNum, int exp) {
        this.uid = uid;
        this.speciesNum = speciesNum;
        this.exp = exp;
    }

    public int uid() {
        return uid;
    }

    public int speciesNum() {
        return speciesNum;
    }

    public int exp() {
        return exp;
    }

    public void setExp(int exp) {
        this.exp = exp;
    }
}
