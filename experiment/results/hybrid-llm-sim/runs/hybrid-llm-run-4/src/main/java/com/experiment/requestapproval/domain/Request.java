package com.experiment.requestapproval.domain;

import javax.persistence.Access;
import javax.persistence.AccessType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "requests")
@Access(AccessType.FIELD)
public class Request {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, name = "author_id", length = 36)
    private String authorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequestStatus status = RequestStatus.DRAFT;

    protected Request() {
    }

    public Request(UUID id, String title, String description, UUID authorId) {
        this.id = id.toString();
        this.title = title;
        this.description = description;
        this.authorId = authorId.toString();
        this.status = RequestStatus.DRAFT;
    }

    public UUID getId() {
        return UUID.fromString(id);
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public UUID getAuthorId() {
        return UUID.fromString(authorId);
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }
}
