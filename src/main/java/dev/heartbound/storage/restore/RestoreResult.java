package dev.heartbound.storage.restore;

import java.util.Optional;

/**
 * Результат операции восстановления или обнаружения.
 *
 * Не содержит исключений; причина отказа — в поле reason.
 * Это упрощает вызов из будущего UI/механизма выбора мира.
 */
public sealed interface RestoreResult {

    /** Успешное восстановление. */
    record Success(java.util.UUID txId, String publishedSha256) implements RestoreResult {}

    /** SHA-256 исходного и нового файлов совпадают; восстановление не требуется. */
    record AlreadyMatches(String sha256) implements RestoreResult {}

    /** Остановлено до публикации; целевой файл не изменялся. */
    record AbortedBeforePublish(java.util.UUID txId, String reason) implements RestoreResult {}

    /** Требуется ручное разрешение; автодействия запрещены. */
    record ManualInterventionRequired(
            Optional<java.util.UUID> txId,
            RestoreState state,
            String reason
    ) implements RestoreResult {}

    /** Восстановление не начиналось по внешней причине (валидация, блокировки, путь). */
    record Refused(String reason) implements RestoreResult {}
}