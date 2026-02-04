package com.library;

import java.sql.Timestamp;

public class DeleteAudit {
    private Integer id;
    private Integer accessionId;
    private String accessionNo;
    private String tableName;
    private String deletedBy;
    private String reason;
    private Timestamp deletedAt;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getAccessionId() { return accessionId; }
    public void setAccessionId(Integer accessionId) { this.accessionId = accessionId; }
    public String getAccessionNo() { return accessionNo; }
    public void setAccessionNo(String accessionNo) { this.accessionNo = accessionNo; }
    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }
    public String getDeletedBy() { return deletedBy; }
    public void setDeletedBy(String deletedBy) { this.deletedBy = deletedBy; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Timestamp getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Timestamp deletedAt) { this.deletedAt = deletedAt; }
}
