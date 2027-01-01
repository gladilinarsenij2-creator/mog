package dev.mog.client.core;

/** Контракт доверенного расширения. Все вызовы выполняются в клиентском потоке. */
public interface StudioExtension extends AutoCloseable {
    /** Инициализация при загрузке новой версии расширения. */
    void start();
    /** Вызывается после успешного применения профиля. */
    void onProfile(String profileName);
    /** Отписка от событий и освобождение ресурсов перед заменой. */
    @Override void close();
}
