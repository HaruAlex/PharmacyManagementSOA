package models;

public final class KnowledgeFilter {
    private final String keyword;
    private final String category;
    private final String roleCode;
    private final Integer branchId;
    private final boolean globalBranchOnly;
    private final Boolean active;
    private final String indexStatus;
    private final int page;
    private final int size;

    public KnowledgeFilter(
            String keyword,
            String category,
            String roleCode,
            Integer branchId,
            boolean globalBranchOnly,
            Boolean active,
            String indexStatus,
            int page,
            int size) {
        this.keyword = keyword;
        this.category = category;
        this.roleCode = roleCode;
        this.branchId = branchId;
        this.globalBranchOnly = globalBranchOnly;
        this.active = active;
        this.indexStatus = indexStatus;
        this.page = Math.max(0, page);
        this.size = Math.min(100, Math.max(1, size));
    }

    public String getKeyword() { return keyword; }
    public String getCategory() { return category; }
    public String getRoleCode() { return roleCode; }
    public Integer getBranchId() { return branchId; }
    public boolean isGlobalBranchOnly() { return globalBranchOnly; }
    public Boolean getActive() { return active; }
    public String getIndexStatus() { return indexStatus; }
    public int getPage() { return page; }
    public int getSize() { return size; }
}
