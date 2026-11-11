package fixtures.adapter.security;

import fixtures.adapter.storage.StorageFixture;

/** Нарушитель: security-адаптер зависит от storage-адаптера. */
public class SecurityUsesStorageFixture {

    private final StorageFixture storage = new StorageFixture();
}
