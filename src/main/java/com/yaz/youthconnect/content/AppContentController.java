package com.yaz.youthconnect.content;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.locations.District;
import com.yaz.youthconnect.locations.Province;
import com.yaz.youthconnect.locations.ProvinceRepository;
import com.yaz.youthconnect.locations.ServiceLocator;
import com.yaz.youthconnect.locations.ServiceLocatorOperatingHours;
import com.yaz.youthconnect.locations.ServiceLocatorRepository;
import com.yaz.youthconnect.locations.ServiceLocatorService;
import com.yaz.youthconnect.security.CurrentUser;
import com.yaz.youthconnect.users.User;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Mobile app content endpoints (api/views.py). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "App - Content")
public class AppContentController {

    private final HelplineRepository helplines;
    private final SocialLinkRepository socialLinks;
    private final KnowledgeBaseCategoryRepository categories;
    private final KnowledgeBaseTopicRepository topics;
    private final KnowledgeBaseTopicLikeRepository topicLikes;
    private final QuoteRepository quotes;
    private final QuoteBookmarkRepository bookmarks;
    private final QuoteLikeRepository quoteLikes;
    private final WordRepository words;
    private final FaqCategoryRepository faqCategories;
    private final FaqRepository faqs;
    private final ServiceLocatorRepository locators;
    private final ProvinceRepository provinces;
    private final MediaStorage media;

    public AppContentController(HelplineRepository helplines, SocialLinkRepository socialLinks,
                                KnowledgeBaseCategoryRepository categories, KnowledgeBaseTopicRepository topics,
                                KnowledgeBaseTopicLikeRepository topicLikes, QuoteRepository quotes,
                                QuoteBookmarkRepository bookmarks, QuoteLikeRepository quoteLikes,
                                WordRepository words, FaqCategoryRepository faqCategories, FaqRepository faqs,
                                ServiceLocatorRepository locators, ProvinceRepository provinces, MediaStorage media) {
        this.helplines = helplines;
        this.socialLinks = socialLinks;
        this.categories = categories;
        this.topics = topics;
        this.topicLikes = topicLikes;
        this.quotes = quotes;
        this.bookmarks = bookmarks;
        this.quoteLikes = quoteLikes;
        this.words = words;
        this.faqCategories = faqCategories;
        this.faqs = faqs;
        this.locators = locators;
        this.provinces = provinces;
        this.media = media;
    }

    @GetMapping("/details/")
    @Operation(summary = "Everything the app home needs: helpline, knowledge base, quotes, words, FAQs, "
            + "service locators, provinces with districts")
    public ResponseEntity<Object> details() {
        User user = CurrentUser.get();
        Optional<Helpline> helpline = helplines.findById(1L);
        if (helpline.isEmpty()) {
            return ApiResponse.error(404, "Helpline not found.");
        }
        Helpline h = helpline.get();

        Map<String, Object> helplineData = new LinkedHashMap<>();
        helplineData.put("id", h.getId());
        helplineData.put("title", h.getTitle());
        helplineData.put("description", h.getDescription());
        helplineData.put("created_at", Json.dt(h.getCreatedAt()));
        helplineData.put("social_links_data", socialLinks.findByIsActiveTrueOrderByCreatedAtDesc().stream().map(l -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("platform", l.getPlatform());
            m.put("url", l.getUrl());
            m.put("created_at", Json.dt(l.getCreatedAt()));
            return m;
        }).toList());

        List<Map<String, Object>> categoriesData = categories.findByIsActiveTrueOrderByCreatedAtDesc().stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("name", c.getName());
            m.put("image", media.relativeUrl(c.getImage()));
            m.put("created_at", Json.dt(c.getCreatedAt()));
            return m;
        }).toList();

        Set<Long> likedTopics = topicLikes.findTopicIdsLikedBy(user.getId());
        List<Map<String, Object>> topicsData = topics.findByIsActiveTrueOrderByCreatedAtDesc().stream().map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("title", t.getTitle());
            m.put("description", t.getDescription());
            m.put("category_id", t.getCategory().getId());
            m.put("is_liked", likedTopics.contains(t.getId()));
            m.put("total_likes", t.getTotalLikes());
            m.put("created_at", Json.dt(t.getCreatedAt()));
            return m;
        }).toList();

        Map<Long, Instant> userBookmarks = bookmarks.findByUserId(user.getId()).stream()
                .collect(Collectors.toMap(b -> b.getQuote().getId(), QuoteBookmark::getUpdatedAt, (a, b) -> a));
        Set<Long> likedQuotes = quoteLikes.findQuoteIdsLikedBy(user.getId());
        List<Map<String, Object>> quotesData = quotes.findByIsActiveTrueOrderByCreatedAtDesc().stream().map(q -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", q.getId());
            m.put("text", q.getText());
            m.put("author", q.getAuthor());
            m.put("is_bookmark", userBookmarks.containsKey(q.getId()));
            m.put("bookmark_updated_at", Json.dt(userBookmarks.get(q.getId())));
            m.put("is_liked", likedQuotes.contains(q.getId()));
            m.put("total_likes", q.getTotalLikes());
            m.put("created_at", Json.dt(q.getCreatedAt()));
            return m;
        }).toList();

        List<Map<String, Object>> wordsData = words.findByIsActiveTrueOrderByNameAsc().stream().map(w -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", w.getId());
            m.put("name", w.getName());
            m.put("description", w.getDescription());
            m.put("created_at", Json.dt(w.getCreatedAt()));
            return m;
        }).toList();

        List<Map<String, Object>> faqCategoriesData = faqCategories.findByIsActiveTrueOrderByCreatedAtDesc().stream()
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("name", c.getName());
                    m.put("created_at", Json.dt(c.getCreatedAt()));
                    return m;
                }).toList();

        List<Map<String, Object>> faqsData = faqs.findActive().stream().map(f -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", f.getId());
            m.put("question", f.getQuestion());
            m.put("answer", f.getAnswer());
            m.put("category_id", f.getCategory().getId());
            m.put("created_at", Json.dt(f.getCreatedAt()));
            return m;
        }).toList();

        List<Map<String, Object>> locatorsData = locators.findByIsActiveTrueOrderByCreatedAtDesc().stream()
                .map(this::locator).toList();

        List<Map<String, Object>> provincesData = new ArrayList<>();
        for (Province p : provinces.findActiveWithDistricts()) {
            List<Map<String, Object>> ds = p.getDistricts().stream().filter(District::isActive).map(d -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", d.getId());
                m.put("name", d.getName());
                m.put("code", d.getCode());
                return m;
            }).toList();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("name", p.getName());
            m.put("code", p.getCode());
            m.put("districts", ds);
            m.put("district_count", ds.size());
            provincesData.add(m);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("helpline_details", helplineData);
        data.put("knowledge_base_categories", categoriesData);
        data.put("topics_data", topicsData);
        data.put("quotes", quotesData);
        data.put("words", wordsData);
        data.put("faqs_category", faqCategoriesData);
        data.put("faqs", faqsData);
        data.put("service_locators", locatorsData);
        data.put("provinces_with_districts", provincesData);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("data", data);
        body.put("status_code", 200);
        return ResponseEntity.ok(body);
    }

    private Map<String, Object> locator(ServiceLocator s) {
        Function<ServiceLocatorService, Map<String, Object>> service = sv -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", sv.getId());
            m.put("service_name", sv.getServiceName());
            m.put("is_active", sv.isActive());
            return m;
        };
        Function<ServiceLocatorOperatingHours, Map<String, Object>> hours = oh -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", oh.getId());
            m.put("day_of_week", oh.getDayOfWeek());
            m.put("day_display", oh.getDayDisplay());
            m.put("start_time", Json.hm(oh.getStartTime()));
            m.put("end_time", Json.hm(oh.getEndTime()));
            m.put("is_active", oh.isActive());
            return m;
        };
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("name", s.getName());
        m.put("logo", media.relativeUrl(s.getLogo()));
        m.put("contact_person", s.getContactPerson());
        m.put("phone_number", s.getPhoneNumber());
        m.put("province_id", s.getProvince().getId());
        m.put("province", s.getProvince().getName());
        m.put("district_id", s.getDistrict() == null ? null : s.getDistrict().getId());
        m.put("district", s.getDistrict() == null ? null : s.getDistrict().getName());
        m.put("latitude", Json.decimalAsFloat(s.getLatitude()));
        m.put("longitude", Json.decimalAsFloat(s.getLongitude()));
        m.put("whatsapp_url", s.getWhatsappUrl());
        m.put("facebook_url", s.getFacebookUrl());
        m.put("twitter_url", s.getTwitterUrl());
        m.put("youtube_url", s.getYoutubeUrl());
        m.put("whatsapp_active", s.isWhatsappActive());
        m.put("facebook_active", s.isFacebookActive());
        m.put("twitter_active", s.isTwitterActive());
        m.put("youtube_active", s.isYoutubeActive());
        m.put("services", s.getServices().stream().filter(ServiceLocatorService::isActive).map(service).toList());
        // Model ordering is ['day_of_week'] (alphabetical) for this endpoint.
        m.put("operating_hours", s.getOperatingHours().stream().filter(ServiceLocatorOperatingHours::isActive)
                .map(hours).toList());
        return m;
    }

    // ------------------------------------------------------------ toggles

    @PostMapping("/quotes/bookmarks/{quote_id}/")
    @Operation(summary = "Bookmark a quote, or remove the bookmark if it exists")
    public ResponseEntity<Object> bookmarkQuote(@PathVariable("quote_id") Long quoteId) {
        User user = CurrentUser.get();
        Optional<Quote> quote = quotes.findByIdAndIsActiveTrue(quoteId);
        if (quote.isEmpty()) {
            return ApiResponse.error(404, "Quote not found.");
        }
        Optional<QuoteBookmark> existing = bookmarks.findByUserIdAndQuoteId(user.getId(), quoteId);
        if (existing.isPresent()) {
            bookmarks.delete(existing.get());
            return ApiResponse.ok("Quote unbookmarked successfully.");
        }
        QuoteBookmark b = new QuoteBookmark();
        b.setUser(user);
        b.setQuote(quote.get());
        bookmarks.save(b);
        return ApiResponse.success(201).message("Quote bookmarked successfully.").build();
    }

    @PostMapping("/quotes/likes/{quote_id}/")
    @Operation(summary = "Like a quote, or unlike it if already liked")
    public ResponseEntity<Object> likeQuote(@PathVariable("quote_id") Long quoteId) {
        User user = CurrentUser.get();
        Optional<Quote> quote = quotes.findByIdAndIsActiveTrue(quoteId);
        if (quote.isEmpty()) {
            return ApiResponse.error(404, "Quote not found.");
        }
        Optional<QuoteLike> existing = quoteLikes.findByUserIdAndQuoteId(user.getId(), quoteId);
        if (existing.isPresent()) {
            quoteLikes.delete(existing.get());
            return ApiResponse.ok("Quote unliked successfully.");
        }
        QuoteLike l = new QuoteLike();
        l.setUser(user);
        l.setQuote(quote.get());
        quoteLikes.save(l);
        return ApiResponse.success(201).message("Quote liked successfully.").build();
    }

    @PostMapping("/knowledge-base/topics/likes/{topic_id}/")
    @Operation(summary = "Like a knowledge base topic, or unlike it if already liked")
    public ResponseEntity<Object> likeTopic(@PathVariable("topic_id") Long topicId) {
        User user = CurrentUser.get();
        Optional<KnowledgeBaseTopic> topic = topics.findByIdAndIsActiveTrue(topicId);
        if (topic.isEmpty()) {
            return ApiResponse.error(404, "Knowledge base topic not found.");
        }
        Optional<KnowledgeBaseTopicLike> existing = topicLikes.findByUserIdAndTopicId(user.getId(), topicId);
        if (existing.isPresent()) {
            topicLikes.delete(existing.get());
            return ApiResponse.ok("Knowledge base topic unliked successfully.");
        }
        KnowledgeBaseTopicLike l = new KnowledgeBaseTopicLike();
        l.setUser(user);
        l.setTopic(topic.get());
        topicLikes.save(l);
        return ApiResponse.success(201).message("Knowledge base topic liked successfully.").build();
    }
}
