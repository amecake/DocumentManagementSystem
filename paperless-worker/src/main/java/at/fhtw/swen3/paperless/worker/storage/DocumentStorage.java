package at.fhtw.swen3.paperless.worker.storage;

import java.nio.file.Path;

public interface DocumentStorage {

    /** Downloads the stored PDF to the target file. */
    void download(String storageKey, Path target);
}
