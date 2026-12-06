package com.lacking.ulkeler.model;

import java.util.Random;

/** Kisi ismi uretici: genis ad ve soyad havuzlari, farkli kulturlerden. */
public final class Names {
    private Names() {}

    private static final String[] FIRST = {
            // Turk
            "Aras", "Selim", "Kemal", "Tarık", "Yusuf", "Rüstem", "Emir", "Kaan", "Berk", "Cem", "Deniz", "Efe", "Furkan",
            "Gökhan", "Haluk", "İlker", "Kerem", "Levent", "Mert", "Necati", "Orhan", "Polat", "Rıza", "Savaş", "Tolga",
            "Umut", "Volkan", "Yiğit", "Zeki", "Alp", "Bora", "Cenk", "Doruk", "Ege", "Fatih", "Gürkan", "Hakan", "Murat",
            "Onur", "Ozan", "Sinan", "Taner", "Uğur", "Barış", "Burak", "Oğuz", "Mehmet", "Ahmet", "Ali", "Hasan", "Ömer",
            "Serhat", "Timur", "Batuhan", "Çağan", "Doğan", "Ersin", "Fırat", "Koray", "Mazlum", "Nihat", "Sedat", "Veli",
            "Ayşe", "Elif", "Zeynep", "Derya", "Esra", "Selin", "Defne", "Nehir", "Ceren", "Pınar",
            // Slav / Dogu Avrupa
            "Viktor", "Marek", "Ilya", "Anton", "Boris", "Dmitri", "Fedor", "Gleb", "Igor", "Jakub", "Konstantin", "Lev",
            "Maksim", "Nikolai", "Oleg", "Pavel", "Radek", "Sergei", "Tomasz", "Vadim", "Yuri", "Zoran", "Stefan", "Vlad",
            "Mikhail", "Alexei", "Andrei", "Bogdan", "Dragan", "Milan", "Petar", "Luka", "Ivan", "Natalia", "Olga", "Irina",
            // Bati / Kuzey
            "Dorian", "Lucian", "Adrian", "Bruno", "Conrad", "Dante", "Edgar", "Felix", "Gregor", "Hugo", "Isaac", "Julian",
            "Klaus", "Leon", "Marcus", "Nils", "Otto", "Philip", "Quentin", "Rafael", "Sebastian", "Theo", "Ulrich",
            "Victor", "Wilhelm", "Xavier", "Erik", "Lars", "Sven", "Magnus", "Rolf", "Axel", "Henrik", "Johan", "Matteo",
            "Carlos", "Diego", "Mateo", "Pedro", "Rodrigo", "Santiago", "Alessandro", "Enzo", "Luca",
            // Dogu / Orta Dogu
            "Hamza", "Idris", "Jamal", "Karim", "Malik", "Nasser", "Omar", "Rashid", "Samir", "Tariq", "Walid", "Yasin",
            "Zahir", "Farid", "Hakim", "Ibrahim", "Khalid", "Layth", "Mansur", "Rustam", "Dariush", "Kian", "Babak"};

    private static final String[] LAST = {
            // Turk
            "Demirtaş", "Aydoğan", "Karaçay", "Yıldırım", "Tekin", "Arslan", "Bozkurt", "Sarıkaya", "Kılıç", "Çelik",
            "Yılmaz", "Kaya", "Demir", "Şahin", "Öztürk", "Aydın", "Özdemir", "Arıkan", "Aksoy", "Çakır", "Erdem",
            "Güneş", "Koç", "Polat", "Taş", "Uçar", "Yalçın", "Bulut", "Duman", "Eren", "Gür", "Işık", "Kalkan",
            "Korkmaz", "Oral", "Özkan", "Sezer", "Tuna", "Ünal", "Vural", "Yavuz", "Akın", "Balcı", "Cömert",
            "Doğru", "Ekinci", "Fidan", "Günay", "Hançer", "İnan", "Karahan", "Mutlu", "Narin", "Oktay",
            "Pehlivan", "Sönmez", "Toprak", "Uysal", "Yücel", "Zorlu", "Çınar", "Dinç", "Aslan", "Kurt", "Tunç",
            "Karataş", "Kızılay", "Akbulut", "Gökçe", "Şimşek", "Altın", "Bayram", "Savaşçı", "Çetin", "Durmaz",
            // Slav / Dogu Avrupa
            "Volkov", "Morozov", "Petrov", "Kovač", "Ivanov", "Smirnov", "Kuznetsov", "Popov", "Sokolov", "Lebedev",
            "Novak", "Horvat", "Kowalski", "Nowak", "Wiśniewski", "Dvořák", "Svoboda", "Marinković", "Jovanović",
            "Orlov", "Zakharov", "Belov", "Gromov", "Kozlov", "Medvedev", "Fedorov", "Vasiliev", "Antonov", "Titov",
            // Bati / Kuzey
            "Brandt", "Hale", "Reyes", "Hartmann", "Lindberg", "Kessler", "Falk", "Roth", "Weiss", "Schneider",
            "Berger", "Moreau", "Laurent", "Rossi", "Bianchi", "Conti", "Silva", "Navarro", "Castillo", "Herrera",
            "Blackwood", "Ashford", "Whitmore", "Calloway", "Draven", "Holloway", "Sinclair", "Thorne", "Wolfe",
            "Strand", "Nyberg", "Halvorsen", "Eriksen", "Dahl", "Berg", "Lund",
            // Dogu / Orta Dogu
            "Al-Hakim", "Haddad", "Nasr", "Farouk", "Zahrani", "Rahimi", "Karimi", "Hosseini", "Aziz", "Mansour",
            "Qureshi", "Siddiqui", "Bakr", "Taher", "Sabri"};

    /** Rastgele "Ad Soyad". */
    public static String person(Random r) {
        return FIRST[r.nextInt(FIRST.length)] + " " + LAST[r.nextInt(LAST.length)];
    }

    /** Ayni soyadi ayni kisiye vermemek icin: ad + verilen soyad (varis/aile icin). */
    public static String withSurname(Random r, String fullName) {
        int sp = fullName.lastIndexOf(' ');
        String last = sp < 0 ? fullName : fullName.substring(sp + 1);
        return FIRST[r.nextInt(FIRST.length)] + " " + last;
    }

    public static int firstCount() {
        return FIRST.length;
    }

    public static int lastCount() {
        return LAST.length;
    }
}
