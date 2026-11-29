package at.fhtw.swen3.paperless.worker.storage;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class MinioDocumentStorage implements DocumentStorage {

    private static final Logger log = LoggerFactory.getLogger(MinioDocumentStorage.class);

    private final MinioClient client;
    private final String bucket;

    public MinioDocumentStorage(MinioClient client, @Value("${minio.bucket}") String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    @Override
    public void download(String storageKey, Path target) {
        try (InputStream in = client.getObject(GetObjectArgs.builder().bucket(bucket).object(storageKey).build());
             OutputStream out = Files.newOutputStream(target)) {
            long bytes = in.transferTo(out);
            log.info("Downloaded {} from MinIO bucket '{}' ({} bytes)", storageKey, bucket, bytes);
        } catch (Exception ex) {
            throw new StorageException("File " + storageKey + " could not be loaded from MinIO", ex);
        }
    }
}
