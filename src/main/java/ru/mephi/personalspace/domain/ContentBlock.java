package ru.mephi.personalspace.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "content_blocks")
public class ContentBlock {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tab_id", nullable = false)
    private Tab tab;

    @Enumerated(EnumType.STRING)
    @Column(name = "block_type", nullable = false, length = 20)
    private BlockType blockType;

    @Column(nullable = false)
    private int position;

    @Column(length = 150)
    private String title;

    @Column(columnDefinition = "text")
    private String body;

    @Column(name = "image_data", columnDefinition = "text")
    private String imageData;

    @Column(name = "link_url", columnDefinition = "text")
    private String linkUrl;

    public ContentBlock() {}

    public Long getId() { return id; }

    public Tab getTab() { return tab; }
    public void setTab(Tab tab) { this.tab = tab; }

    public BlockType getBlockType() { return blockType; }
    public void setBlockType(BlockType blockType) { this.blockType = blockType; }

    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public String getImageData() { return imageData; }
    public void setImageData(String imageData) { this.imageData = imageData; }

    public String getLinkUrl() { return linkUrl; }
    public void setLinkUrl(String linkUrl) { this.linkUrl = linkUrl; }
}
