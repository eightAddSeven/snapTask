package com.example.myapplication.data.entity;

public class SourceMaterialEntity {
    private long id;
    private String type; // IMAGE, TEXT, PDF
    private String contentOrPath;
    private long importTimestamp;

    public SourceMaterialEntity() {}

    public SourceMaterialEntity(long id, String type, String contentOrPath, long importTimestamp) {
        this.id = id;
        this.type = type;
        this.contentOrPath = contentOrPath;
        this.importTimestamp = importTimestamp;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getContentOrPath() { return contentOrPath; }
    public void setContentOrPath(String contentOrPath) { this.contentOrPath = contentOrPath; }

    public long getImportTimestamp() { return importTimestamp; }
    public void setImportTimestamp(long importTimestamp) { this.importTimestamp = importTimestamp; }
}
