package com.narutie;

/** Все глаза и названия их скиллов. Порядок скиллов = кнопки R Z X C V H J U I. */
public enum Eye {
    TENSEIGAN("tenseigan", "Тенсейган", 0x8FE8FF,
            new String[]{"Притяжение", "Отталкивание", "Метеоры с орбиты", "Режим чакры", "Шары Поиска Истины",
                    "Золотой меч", "Гинрин Тенсейхо", "Клетка из шаров", "Сенсорика"},
            new int[]{4, 6, 20, 2, 2, 25, 15, 14, 12}),
    KETSURYUGAN("ketsuryugan", "Кэцурюган", 0xE0485F,
            new String[]{"Кровавая пуля", "Гендзюцу", "Дракон крови", "Кровавый режим", "Кипящая кровь",
                    "Кровавые шипы", "Озеро крови", "Подчинение", "Чутьё крови"},
            new int[]{1, 10, 12, 2, 14, 8, 25, 20, 10}),
    KOKUGAN("kokugan", "Кокуган", 0xFFD21E,
            new String[]{"Сукунахикона: сжатие", "Микро-форма", "Чёрные штыри", "Гигантские кубы",
                    "Возврат из кармана", "Стадия колеса", "", "", ""},
            new int[]{2, 3, 7, 30, 1, 1, 0, 0, 0}),
    DESTRUCTION("destruction", "Глаза разрушения", 0xE0102A,
            new String[]{"Взгляд разрушения", "Магический сон", "Разрушение заклинаний", "Поле разрушения",
                    "Разрушение материи", "Смена формы", "Сокрушение оружия", "Стирание причинности", "Апокалипсис"},
            new int[]{2, 12, 8, 2, 6, 1, 15, 30, 60}),
    HAWK("hawk", "Ястребиный глаз", 0xFFB020,
            new String[]{"", "Прямой выстрел", "Рывок", "Досье цели", "Ульта", "Зум", "",
                    "Уклонение", "Взор ястреба"},
            new int[]{0, 15, 6, 0, 60, 0, 0, 25, 15});

    public static final int SKILLS = 9;
    /** Вторые скиллы Тенсейгана на Shift: слоты 9, 10, 11. */
    public static final int SLOT_MOONFALL = 9, SLOT_RESTORE = 10, SLOT_PUPPETS = 11;
    public static final int SLOTS = 13;

    public final String id;
    public final String title;
    public final int color;
    public final String[] skills;
    private final int[] cooldownSeconds;

    Eye(String id, String title, int color, String[] skills, int[] cooldownSeconds) {
        this.id = id;
        this.title = title;
        this.color = color;
        this.skills = skills;
        this.cooldownSeconds = cooldownSeconds;
    }

    public int bit() {
        return 1 << ordinal();
    }

    public int cooldownTicks(int slot) {
        if (this == HAWK && slot >= SKILLS) {
            // Shift+U, Shift+I, Shift+Z, Shift+V
            return new int[]{45, 40, 30, 180}[slot - SKILLS] * 20;
        }
        if (slot == SLOT_MOONFALL) return 60 * 20;
        if (slot == SLOT_RESTORE) return 10 * 20;
        if (slot == SLOT_PUPPETS) return 45 * 20;
        return cooldownSeconds[slot] * 20;
    }

    public static Eye byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : TENSEIGAN;
    }
}
