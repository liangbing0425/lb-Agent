package com.lb.aiagent.ai.rag;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.markdown.MarkdownDocumentReader;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.hwpf.HWPFDocument;
import org.springframework.util.CollectionUtils;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * 文档加载器
 */
@Component
@Slf4j
public class LoveAppDocumentLoader {

    private final ResourcePatternResolver resourcePatternResolver;

    public LoveAppDocumentLoader(ResourcePatternResolver resourcePatternResolver) {
        this.resourcePatternResolver = resourcePatternResolver;
    }

    /**
     * 加载所有文档（Markdown + Word）
     * @return 文档列表
     */
    public List<Document> loadDocuments() {
        List<Document> documents = new ArrayList<>();
        try {
            Resource[] resources = resourcePatternResolver.getResources("classpath:document/*");
            for (Resource resource : resources) {
                String filename = resource.getFilename();
                if (filename == null) {
                    continue;
                }
                String lowerFilename = filename.toLowerCase();
                List<Document> docs;
                if (lowerFilename.endsWith(".md")) {
                    docs = loadMarkdownDocument(resource, filename);
                } else if (lowerFilename.endsWith(".doc")) {
                    docs = loadDocDocument(resource, filename);
                } else if (lowerFilename.endsWith(".docx")) {
                    docs = loadDocxDocument(resource, filename);
                } else {
                    continue;
                }
                if (!CollectionUtils.isEmpty(docs)) {
                    documents.addAll(docs);
                }
            }
        } catch (IOException e) {
            log.error("文档加载失败", e);
        }
        return documents;
    }

    /**
     * 加载 Markdown 文档（将标题同时存储在内容和元数据中）
     * @param resource 资源
     * @param filename 文件名
     * @return 文档列表
     */
    public List<Document> loadMarkdownDocument(Resource resource, String filename) {
        try {
            MarkdownDocumentReaderConfig config = MarkdownDocumentReaderConfig.builder()
                    .withHorizontalRuleCreateDocument(true)
                    .withIncludeCodeBlock(false)
                    .withIncludeBlockquote(false)
                    .withAdditionalMetadata("filename", filename)
                    .build();
            MarkdownDocumentReader reader = new MarkdownDocumentReader(resource, config);
            List<Document> documents = reader.get();

            // 将标题同时存储在内容和元数据中
            List<Document> processedDocuments = new ArrayList<>();
            for (Document doc : documents) {
                // 从 metadata 中获取标题（Spring AI 可能使用不同的字段名）
                String header = extractHeaderFromMetadata(doc);
                String content = doc.getText();
                HashMap<String, Object> metadata = new HashMap<>(doc.getMetadata());

                if (header != null && !header.isEmpty() && !content.startsWith(header)) {
                    // 将标题添加到内容开头
                    content = header + "\n" + content;
                }

                // 创建新的 Document 对象
                processedDocuments.add(new Document(content, metadata));
            }
            return processedDocuments;
        } catch (Exception e) {
            log.error("Markdown 文档加载失败: {}", filename, e);
            return new ArrayList<>();
        }
    }

    /**
     * 从 metadata 中提取标题（兼容不同的字段名）
     */
    private String extractHeaderFromMetadata(Document doc) {
        var metadata = doc.getMetadata();
        // 尝试常见的标题字段名
        String[] possibleKeys = {"header", "title", "heading", "section"};
        for (String key : possibleKeys) {
            Object value = metadata.get(key);
            if (value != null && !value.toString().isEmpty()) {
                return value.toString();
            }
        }
        return null;
    }

    /**
     * 加载 Word 文档（.docx），按空行切分
     * @param resource 资源
     * @param filename 文件名
     * @return 文档列表
     */
    public List<Document> loadDocxDocument(Resource resource, String filename) {
        List<Document> documents = new ArrayList<>();
        try (InputStream is = resource.getInputStream()) {
            XWPFDocument document = new XWPFDocument(is);
            StringBuilder currentDoc = new StringBuilder();
            
            for (org.apache.poi.xwpf.usermodel.XWPFParagraph paragraph : document.getParagraphs()) {
                String text = paragraph.getText().trim();
                
                if (text.isEmpty()) {
                    // 空行表示分隔，保存当前文档
                    if (currentDoc.length() > 0) {
                        Document doc = new Document(currentDoc.toString().trim());
                        doc.getMetadata().put("filename", filename);
                        documents.add(doc);
                        currentDoc = new StringBuilder();
                    }
                } else {
                    // 追加到当前文档
                    if (currentDoc.length() > 0) {
                        currentDoc.append("\n");
                    }
                    currentDoc.append(text);
                }
            }
            
            // 处理最后一个文档
            if (currentDoc.length() > 0) {
                Document doc = new Document(currentDoc.toString().trim());
                doc.getMetadata().put("filename", filename);
                documents.add(doc);
            }
        } catch (IOException e) {
            log.error("Word 文档加载失败: {}", filename, e);
        }
        return documents;
    }

    /**
     * 加载 Word 文档（.doc）
     * @param resource 资源
     * @param filename 文件名
     * @return 文档列表
     */
    public List<Document> loadDocDocument(Resource resource, String filename) {
        List<Document> documents = new ArrayList<>();
        try (InputStream is = resource.getInputStream()) {
            HWPFDocument document = new HWPFDocument(is);
            WordExtractor extractor = new WordExtractor(document);
            String content = extractor.getText();
            Document doc = new Document(content);
            doc.getMetadata().put("filename", filename);
            documents.add(doc);
        } catch (IOException e) {
            log.error("Word 文档加载失败: {}", filename, e);
        }
        return documents;
    }
}
