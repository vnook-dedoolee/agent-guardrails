package ru.vnook_dedoolee.model

/**
 * Категория действия агента для контроля доступа.
 */
enum class ActionCategory {
    /** Чтение данных */
    READ,

    /** Запись данных */
    WRITE,

    /** Удаление данных */
    DELETE,

    /** Выполнение кода/команд */
    EXECUTE,

    /** Сетевые операции */
    NETWORK,

    /** Файловая система */
    FILESYSTEM,

    /** Отправка писем */
    EMAIL,

    /** Платёжные операции */
    PAYMENT
}
