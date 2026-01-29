package su.brim.kdr.data;

public enum GraveState {
    FREE,      // Свободна для покупки
    OCCUPIED,  // Занята игроком (куплена, ждет смерти)
    USED       // Использована (содержит лут после смерти)
}
