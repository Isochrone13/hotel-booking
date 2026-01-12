package org.booking.domain;

public enum BookingStatus {
    // Создано локально, но ещё не подтверждено hotel-service
    PENDING,

    // Hotel-service подтвердил доступность и бронь зафиксирована
    CONFIRMED,

    // Не удалось подтвердить (409/таймаут/ошибка) или отменил пользователь
    CANCELLED
}
