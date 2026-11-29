package at.fhtw.swen3.paperless.service;

import at.fhtw.swen3.paperless.messaging.OcrResultEvent;
import at.fhtw.swen3.paperless.messaging.SummaryResultEvent;
import at.fhtw.swen3.paperless.service.dto.DocumentContent;
import at.fhtw.swen3.paperless.service.dto.DocumentDto;
import at.fhtw.swen3.paperless.service.dto.DocumentUpdateDto;

import java.io.InputStream;
import java.util.List;

public interface DocumentService {

    DocumentDto upload(String title, String filename, long fileSize, InputStream content);

    DocumentContent download(Long id);

    /** Stores the result of the OCR worker: status DONE with the text, or status FAILED. */
    void applyOcrResult(OcrResultEvent result);

    /** Stores the result of the GenAI worker: the summary, or status FAILED. */
    void applySummaryResult(SummaryResultEvent result);

    List<DocumentDto> findAll();

    DocumentDto findById(Long id);

    List<DocumentDto> search(String query);

    DocumentDto update(Long id, DocumentUpdateDto update);

    void delete(Long id);

    String addTag(Long documentId, String tagName);

    void removeTag(Long documentId, String tagName);

    List<String> getTags(Long documentId);
}
