package at.fhtw.swen3.paperless.service;

import at.fhtw.swen3.paperless.exception.ConflictException;
import at.fhtw.swen3.paperless.exception.NotFoundException;
import at.fhtw.swen3.paperless.exception.SearchUnavailableException;
import at.fhtw.swen3.paperless.exception.StorageException;
import at.fhtw.swen3.paperless.messaging.DocumentEventPublisher;
import at.fhtw.swen3.paperless.messaging.DocumentUploadedEvent;
import at.fhtw.swen3.paperless.messaging.OcrResultEvent;
import at.fhtw.swen3.paperless.messaging.SummaryResultEvent;
import at.fhtw.swen3.paperless.persistence.entity.DocumentEntity;
import at.fhtw.swen3.paperless.persistence.entity.OcrStatus;
import at.fhtw.swen3.paperless.persistence.entity.SummaryStatus;
import at.fhtw.swen3.paperless.persistence.entity.TagEntity;
import at.fhtw.swen3.paperless.persistence.repository.DocumentRepository;
import at.fhtw.swen3.paperless.persistence.repository.TagRepository;
import at.fhtw.swen3.paperless.search.DocumentSearch;
import at.fhtw.swen3.paperless.service.dto.DocumentContent;
import at.fhtw.swen3.paperless.service.dto.DocumentDto;
import at.fhtw.swen3.paperless.service.dto.DocumentUpdateDto;
import at.fhtw.swen3.paperless.service.mapper.DocumentMapper;
import at.fhtw.swen3.paperless.storage.FileStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class DocumentServiceImpl implements DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentServiceImpl.class);
    private static final String PDF = "application/pdf";

    private final DocumentRepository documentRepository;
    private final DocumentMapper mapper;
    private final TagRepository tagRepository;
    private final DocumentEventPublisher eventPublisher;
    private final FileStorage fileStorage;
    private final DocumentSearch documentSearch;

    public DocumentServiceImpl(DocumentRepository documentRepository, DocumentMapper mapper,
                               TagRepository tagRepository, DocumentEventPublisher eventPublisher,
                               FileStorage fileStorage, DocumentSearch documentSearch) {
        this.documentRepository = documentRepository;
        this.mapper = mapper;
        this.tagRepository = tagRepository;
        this.eventPublisher = eventPublisher;
        this.fileStorage = fileStorage;
        this.documentSearch = documentSearch;
    }

    @Override
    public DocumentDto upload(String title, String filename, long fileSize, InputStream content) {
        // 1. file first: without the file the document would be useless
        String storageKey = fileStorage.store(content, fileSize, PDF);

        DocumentEntity entity = new DocumentEntity();
        entity.setTitle(StringUtils.hasText(title) ? title.trim() : filename);
        entity.setOriginalFilename(filename);
        entity.setContentType(PDF);
        entity.setFileSize(fileSize);
        entity.setStorageKey(storageKey);
        entity.setOcrStatus(OcrStatus.PENDING);

        // 2. metadata; if this fails the stored file would be orphaned, so remove it again
        DocumentEntity saved;
        try {
            saved = documentRepository.save(entity);
        } catch (RuntimeException ex) {
            discardStoredFile(storageKey);
            throw ex;
        }
        log.info("Document uploaded: id={}, file={}, size={} bytes, storageKey={}",
                saved.getId(), filename, fileSize, storageKey);

        // 3. notify the worker
        boolean queued = eventPublisher.publish(
                new DocumentUploadedEvent(saved.getId(), saved.getTitle(), filename, storageKey));
        if (!queued) {
            // the upload itself worked, but nobody will process the document: make that visible
            saved.setOcrStatus(OcrStatus.FAILED);
            log.warn("Document {} saved, but the OCR message could not be sent (ocrStatus=FAILED)", saved.getId());
        }
        return mapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentContent download(Long id) {
        DocumentEntity entity = getDocument(id);
        if (!StringUtils.hasText(entity.getStorageKey())) {
            throw new NotFoundException("Document " + id + " has no stored file");
        }
        return new DocumentContent(entity.getOriginalFilename(), entity.getContentType(),
                fileStorage.retrieve(entity.getStorageKey()));
    }

    @Override
    public void applyOcrResult(OcrResultEvent result) {
        Optional<DocumentEntity> found = documentRepository.findById(result.documentId());
        if (found.isEmpty()) {
            // e.g. the document was deleted while the OCR was running: nothing to update, no reason to fail
            log.warn("OCR result for unknown document {} ignored", result.documentId());
            return;
        }

        DocumentEntity document = found.get();
        if (result.status() == OcrResultEvent.Status.DONE) {
            document.setOcrStatus(OcrStatus.DONE);
            document.setOcrText(result.text());
            // the GenAI worker gets the same result: with text a summary is on its way
            document.setSummary(null);
            document.setSummaryStatus(StringUtils.hasText(result.text()) ? SummaryStatus.PENDING : null);
            log.info("Document {}: OCR done, {} characters of text", document.getId(),
                    result.text() == null ? 0 : result.text().length());
        } else {
            document.setOcrStatus(OcrStatus.FAILED);
            log.warn("Document {}: OCR failed: {}", document.getId(), result.error());
        }
    }

    @Override
    public void applySummaryResult(SummaryResultEvent result) {
        Optional<DocumentEntity> found = documentRepository.findById(result.documentId());
        if (found.isEmpty()) {
            log.warn("Summary for unknown document {} ignored", result.documentId());
            return;
        }

        DocumentEntity document = found.get();
        if (result.status() == SummaryResultEvent.Status.DONE) {
            document.setSummary(result.summary());
            document.setSummaryStatus(SummaryStatus.DONE);
            log.info("Document {}: summary stored, {} characters", document.getId(),
                    result.summary() == null ? 0 : result.summary().length());
        } else {
            document.setSummaryStatus(SummaryStatus.FAILED);
            log.warn("Document {}: summary failed: {}", document.getId(), result.error());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentDto> findAll() {
        return mapper.toDtos(documentRepository.findAll());
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentDto findById(Long id) {
        return mapper.toDto(getDocument(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentDto> search(String query) {
        if (!StringUtils.hasText(query)) {
            return findAll();
        }
        String term = query.trim();

        List<Long> hitIds;
        try {
            hitIds = documentSearch.searchIds(term);
        } catch (SearchUnavailableException ex) {
            log.warn("Search index not available, searching the titles instead: {}", ex.getMessage());
            return mapper.toDtos(documentRepository.findByTitleContainingIgnoreCase(term));
        }
        if (hitIds.isEmpty()) {
            return List.of();
        }

        // keep the order of the index (best match first); ids of documents deleted in the meantime are skipped
        Map<Long, DocumentEntity> loaded = documentRepository.findAllById(hitIds).stream()
                .collect(Collectors.toMap(DocumentEntity::getId, Function.identity()));
        List<DocumentEntity> found = hitIds.stream()
                .map(loaded::get)
                .filter(Objects::nonNull)
                .toList();
        return mapper.toDtos(found);
    }

    @Override
    public DocumentDto update(Long id, DocumentUpdateDto update) {
        DocumentEntity entity = getDocument(id);
        entity.setTitle(update.title().trim());
        log.info("Document {} metadata updated", id);
        // flush so that @PreUpdate sets updatedAt before the entity is mapped to the DTO
        return mapper.toDto(documentRepository.saveAndFlush(entity));
    }

    @Override
    public void delete(Long id) {
        DocumentEntity entity = getDocument(id);
        documentRepository.delete(entity);
        discardStoredFile(entity.getStorageKey());
        log.info("Document {} deleted", id);
    }

    @Override
    public String addTag(Long documentId, String tagName) {
        DocumentEntity document = getDocument(documentId);
        String name = normalize(tagName);
        TagEntity tag = tagRepository.findByName(name)
                .orElseGet(() -> tagRepository.save(new TagEntity(name)));
        if (!document.getTags().add(tag)) {
            throw new ConflictException("Document " + documentId + " already has tag '" + name + "'");
        }
        log.info("Tag '{}' added to document {}", name, documentId);
        return name;
    }

    @Override
    public void removeTag(Long documentId, String tagName) {
        DocumentEntity document = getDocument(documentId);
        String name = normalize(tagName);
        if (document.getTags().removeIf(tag -> tag.getName().equals(name))) {
            log.info("Tag '{}' removed from document {}", name, documentId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getTags(Long documentId) {
        return getDocument(documentId).getTags().stream()
                .map(TagEntity::getName)
                .sorted()
                .toList();
    }

    private void discardStoredFile(String storageKey) {
        if (!StringUtils.hasText(storageKey)) {
            return;
        }
        try {
            fileStorage.delete(storageKey);
        } catch (StorageException ex) {
            // the database is the source of truth: a leftover object is logged, not propagated
            log.warn("Stored file {} could not be removed, it stays orphaned in the bucket", storageKey);
        }
    }

    private static String normalize(String tagName) {
        return tagName.trim().toLowerCase(Locale.ROOT);
    }

    private DocumentEntity getDocument(Long id) {
        return documentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Document " + id + " not found"));
    }
}
