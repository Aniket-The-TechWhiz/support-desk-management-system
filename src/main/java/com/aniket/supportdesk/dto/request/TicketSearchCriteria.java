package com.aniket.supportdesk.dto.request;

import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;

/**
 * Filter / paging / sorting parameters shared by every ticket list (REST and UI).
 * Bound automatically from query-string parameters.
 */
public class TicketSearchCriteria {

    /** ALL (default, role-scoped), CREATED, ASSIGNED or UNASSIGNED. */
    private String type = "ALL";
    private TicketStatus status;
    private TicketPriority priority;
    private Long categoryId;
    private String q;
    private Boolean overdue;
    private int page = 0;
    private int size = 10;
    private String sortBy = "createdAt";
    private String dir = "desc";

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public TicketStatus getStatus() { return status; }
    public void setStatus(TicketStatus status) { this.status = status; }

    public TicketPriority getPriority() { return priority; }
    public void setPriority(TicketPriority priority) { this.priority = priority; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getQ() { return q; }
    public void setQ(String q) { this.q = q; }

    public Boolean getOverdue() { return overdue; }
    public void setOverdue(Boolean overdue) { this.overdue = overdue; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }

    public String getSortBy() { return sortBy; }
    public void setSortBy(String sortBy) { this.sortBy = sortBy; }

    public String getDir() { return dir; }
    public void setDir(String dir) { this.dir = dir; }

    /** Filter part of a query string (starts with '&', empty when no filter is set) used to build pager links. */
    public String queryString() {
        StringBuilder sb = new StringBuilder();
        if (status != null) sb.append("&status=").append(status.name());
        if (priority != null) sb.append("&priority=").append(priority.name());
        if (categoryId != null) sb.append("&categoryId=").append(categoryId);
        if (q != null && !q.isBlank()) {
            sb.append("&q=").append(UriUtils.encodeQueryParam(q.trim(), StandardCharsets.UTF_8));
        }
        if (Boolean.TRUE.equals(overdue)) sb.append("&overdue=true");
        if (type != null && !type.isBlank() && !"ALL".equalsIgnoreCase(type)) {
            sb.append("&type=").append(UriUtils.encodeQueryParam(type.trim(), StandardCharsets.UTF_8));
        }
        return sb.toString();
    }
}
