package dev.heartbound.storage.restore;

/**
 * Состояния журнала восстановления.
 *
 * Смысл:
 * - PREPARING: подготовка временных файлов, целевой файл не изменялся.
 * - SWAPPING: все проверки пройдены, публикация ещё не начиналась.
 * - PUBLISH_INTENT: намерение опубликовать записано до вызова Files.move.
 * - COMMITTED: целевой файл опубликован и проверен по SHA-256.
 * - ROLLBACK_IN_PROGRESS: откат начат; целевой файл может изменяться.
 * - ROLLED_BACK: исходное состояние подтверждено проверкой SHA-256.
 * - MANUAL_INTERVENTION_REQUIRED: автодействия запрещены.
 */
public enum RestoreState {
    PREPARING,
    SWAPPING,
    PUBLISH_INTENT,
    COMMITTED,
    ROLLBACK_IN_PROGRESS,
    ROLLED_BACK,
    MANUAL_INTERVENTION_REQUIRED
}