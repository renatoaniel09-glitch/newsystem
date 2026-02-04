package com.library;

import java.time.OffsetDateTime;

public class Notification {
    public Integer id;
    public String userTo;
    public String userFrom;
    public String message;
    public String accessionNo;
    public OffsetDateTime createdAt;
    public boolean isRead;
}
