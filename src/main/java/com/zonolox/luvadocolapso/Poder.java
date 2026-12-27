package com.zonolox.luvadocolapso;

/** Os 8 poderes da luva, na ordem em que aparecem na roda. */
public enum Poder {
    PUXAO("puxao", 0x59D8FF, 10),
    METEORO("meteoro", 0xFF7A2B, 160),
    BURACO("buraco", 0xA24BFF, 500),
    CONGELAR("congelar", 0xBFF4FF, 500),
    VOLTAR("voltar", 0xFFD24A, 400),
    SALTO("salto", 0x3DFFB0, 60),
    TAMANHO("tamanho", 0xFF6BD0, 30),
    COLAPSO("colapso", 0xFF2E3E, 1200);

    public static final Poder[] TODOS = values();
    public final String id;
    public final int cor;
    public final int recarga;

    Poder(String id, int cor, int recarga) {
        this.id = id;
        this.cor = cor;
        this.recarga = recarga;
    }

    public String chave() { return "poder.luvadocolapso." + id; }

    public static Poder de(int i) { return TODOS[Math.floorMod(i, TODOS.length)]; }

    public float r() { return (cor >> 16 & 255) / 255f; }
    public float g() { return (cor >> 8 & 255) / 255f; }
    public float b() { return (cor & 255) / 255f; }
}
