package com.yaz.youthconnect.content;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.MediaStorage;

/** Ports of the admin_panel content serializers (used with request context, so image URLs are absolute). */
@Component
public class ContentMapper {

    private final MediaStorage media;

    public ContentMapper(MediaStorage media) {
        this.media = media;
    }

    /** SocialLinkDetailSerializer. */
    public Map<String, Object> socialLink(SocialLink s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("platform", s.getPlatform());
        m.put("url", s.getUrl());
        m.put("is_active", s.isActive());
        m.put("created_at", Json.dt(s.getCreatedAt()));
        return m;
    }

    /** KnowledgeBaseCategorySerializer. */
    public Map<String, Object> kbCategory(KnowledgeBaseCategory c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("description", c.getDescription());
        m.put("image", media.url(c.getImage()));
        m.put("is_active", c.isActive());
        m.put("topic_count", c.getTopicCount());
        m.put("created_at", Json.dt(c.getCreatedAt()));
        return m;
    }

    /** KnowledgeBaseTopicSerializer. */
    public Map<String, Object> kbTopic(KnowledgeBaseTopic t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("title", t.getTitle());
        m.put("description", t.getDescription());
        m.put("category", t.getCategory() == null ? null : t.getCategory().getId());
        m.put("is_active", t.isActive());
        m.put("created_at", Json.dt(t.getCreatedAt()));
        return m;
    }

    /** QuoteSerializer. */
    public Map<String, Object> quote(Quote q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("text", q.getText());
        m.put("author", q.getAuthor());
        m.put("is_active", q.isActive());
        m.put("total_likes", q.getTotalLikes());
        m.put("created_at", Json.dt(q.getCreatedAt()));
        return m;
    }

    /** WordSerializer (admin). */
    public Map<String, Object> word(Word w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", w.getId());
        m.put("name", w.getName());
        m.put("description", w.getDescription());
        m.put("is_active", w.isActive());
        m.put("created_at", Json.dt(w.getCreatedAt()));
        return m;
    }

    /** FAQCategorySerializer. */
    public Map<String, Object> faqCategory(FaqCategory c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("is_active", c.isActive());
        m.put("faq_count", c.getFaqCount());
        m.put("created_at", Json.dt(c.getCreatedAt()));
        return m;
    }

    /** FAQSerializer. */
    public Map<String, Object> faq(Faq f) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", f.getId());
        m.put("question", f.getQuestion());
        m.put("answer", f.getAnswer());
        m.put("category", f.getCategory() == null ? null : f.getCategory().getId());
        m.put("is_active", f.isActive());
        m.put("created_at", Json.dt(f.getCreatedAt()));
        return m;
    }
}
