package models;

import java.util.List;

/**
 * Kết quả phân trang chuẩn theo API-Contract-v1.1 (page bắt đầu từ 0).
 */
public final class PagedResult<T> {
    private final List<T> items;
    private final int page;
    private final int size;
    private final long totalItems;
    private final int totalPages;

    public PagedResult(List<T> items, int page, int size, long totalItems) {
        this.items = List.copyOf(items);
        this.page = page;
        this.size = size;
        this.totalItems = totalItems;
        this.totalPages = size <= 0 ? 0 : (int) Math.ceil((double) totalItems / size);
    }

    public List<T> getItems() {
        return items;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public long getTotalItems() {
        return totalItems;
    }

    public int getTotalPages() {
        return totalPages;
    }
}
