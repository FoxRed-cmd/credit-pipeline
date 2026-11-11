package fixtures.adapter.storage;

import fixtures.adapter.event.EventFixture;

/** Нарушитель: storage-адаптер зависит от event-адаптера. */
public class StorageUsesEventFixture {

    private final EventFixture event = new EventFixture();
}
