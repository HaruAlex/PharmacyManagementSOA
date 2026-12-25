package models;

import java.time.Instant;

public final class DocumentChunk {
    private int chunkId;
    private int documentId;
    private String documentTitle;
    private String category;
    private Integer branchId;
    private int chunkOrder;
    private String sectionTitle;
    private String content;
    private String normalizedKeywords;
    private int tokenEstimate;
    private String embeddingModel;
    private int embeddingDim;
    private byte[] embeddingVector;
    private Instant createdAt;

    public int getChunkId() { return chunkId; }
    public void setChunkId(int chunkId) { this.chunkId = chunkId; }
    public int getDocumentId() { return documentId; }
    public void setDocumentId(int documentId) { this.documentId = documentId; }
    public String getDocumentTitle() { return documentTitle; }
    public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Integer getBranchId() { return branchId; }
    public void setBranchId(Integer branchId) { this.branchId = branchId; }
    public int getChunkOrder() { return chunkOrder; }
    public void setChunkOrder(int chunkOrder) { this.chunkOrder = chunkOrder; }
    public String getSectionTitle() { return sectionTitle; }
    public void setSectionTitle(String sectionTitle) { this.sectionTitle = sectionTitle; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getNormalizedKeywords() { return normalizedKeywords; }
    public void setNormalizedKeywords(String normalizedKeywords) { this.normalizedKeywords = normalizedKeywords; }
    public int getTokenEstimate() { return tokenEstimate; }
    public void setTokenEstimate(int tokenEstimate) { this.tokenEstimate = tokenEstimate; }
    public String getEmbeddingModel() { return embeddingModel; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
    public int getEmbeddingDim() { return embeddingDim; }
    public void setEmbeddingDim(int embeddingDim) { this.embeddingDim = embeddingDim; }
    public byte[] getEmbeddingVector() { return embeddingVector; }
    public void setEmbeddingVector(byte[] embeddingVector) { this.embeddingVector = embeddingVector; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
