package com.yaz.youthconnect.content;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Cascade;
import com.yaz.youthconnect.common.Crud;
import com.yaz.youthconnect.common.FieldErrors;
import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.common.Specs;
import com.yaz.youthconnect.security.AdminModule;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Knowledge base categories and topics (module "knowledge_base"). */
@RestController
@RequestMapping("/api/v1/admin/knowledge-base")
@AdminModule("knowledge_base")
@Tag(name = "Admin - Knowledge Base")
public class AdminKnowledgeBaseController {

    record CategoryBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name, String description,
                        @Schema(type = "string", format = "binary") String image) {
    }

    record TopicBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title, String description,
                     @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Long category) {
    }

    record ToggleBody(Boolean is_active) {
    }

    private final KnowledgeBaseCategoryRepository categories;
    private final KnowledgeBaseTopicRepository topics;
    private final ContentMapper mapper;
    private final MediaStorage media;
    private final Cascade cascade;

    public AdminKnowledgeBaseController(KnowledgeBaseCategoryRepository categories, KnowledgeBaseTopicRepository topics,
                                        ContentMapper mapper, MediaStorage media, Cascade cascade) {
        this.categories = categories;
        this.topics = topics;
        this.mapper = mapper;
        this.media = media;
        this.cascade = cascade;
    }

    // ------------------------------------------------------------ categories

    @GetMapping("/categories/")
    @Operation(summary = "List categories (?search, ?is_active, ?start_date, ?end_date, ?page, ?page_size)")
    public ResponseEntity<Object> listCategories(HttpServletRequest request) {
        Specification<KnowledgeBaseCategory> spec = Specs.<KnowledgeBaseCategory>bool(request, "is_active", "isActive")
                .and(Specs.search(request, "name", "description"))
                .and(Specs.createdBetween(request));
        return Crud.page(categories, spec, Crud.NEWEST_FIRST, request, mapper::kbCategory);
    }

    @PostMapping("/categories/")
    @Operation(summary = "Create a category", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = CategoryBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = CategoryBody.class))}))
    public ResponseEntity<Object> createCategory(RequestData data) {
        KnowledgeBaseCategory c = new KnowledgeBaseCategory();
        applyCategory(c, data, false);
        categories.save(c);
        return ApiResponse.admin(201, "Knowledge base category created successfully.", mapper.kbCategory(c));
    }

    @GetMapping("/categories/{pk}/")
    @Operation(summary = "Retrieve a category")
    public ResponseEntity<Object> getCategory(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Knowledge base category retrieved successfully.",
                mapper.kbCategory(Crud.get(categories, pk)));
    }

    @RequestMapping(value = "/categories/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a category (PUT = full, PATCH = partial)", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = CategoryBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = CategoryBody.class))}))
    public ResponseEntity<Object> updateCategory(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        KnowledgeBaseCategory c = Crud.get(categories, pk);
        applyCategory(c, data, Crud.isPartial(request));
        categories.save(c);
        return ApiResponse.admin(200, "Knowledge base category updated successfully.", mapper.kbCategory(c));
    }

    @DeleteMapping("/categories/{pk}/")
    @Operation(summary = "Delete a category and its topics")
    public ResponseEntity<Object> deleteCategory(@PathVariable Long pk) {
        Crud.get(categories, pk);
        cascade.delete(pk,
                "delete from KnowledgeBaseTopicLike l where l.topic.id in "
                        + "(select t.id from KnowledgeBaseTopic t where t.category.id = :id)",
                "delete from KnowledgeBaseTopic t where t.category.id = :id",
                "delete from KnowledgeBaseCategory c where c.id = :id");
        return ApiResponse.admin(200, "Knowledge base category deleted successfully.");
    }

    @RequestMapping(value = "/categories/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleCategory(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(categories, pk, data, "Knowledge base category status updated successfully.");
    }

    private void applyCategory(KnowledgeBaseCategory c, RequestData data, boolean partial) {
        FieldErrors e = new FieldErrors();
        String name = e.string(data, "name", true, false, 255, partial);
        String description = e.string(data, "description", false, true, 0, partial);
        FieldErrors.ImageUpdate image = e.imageUpdate(data, "image");
        e.throwIfAny();
        if (name != null) {
            c.setName(name);
        }
        if (data.has("description")) {
            c.setDescription(description);
        }
        c.setImage(media.apply(image, c.getImage(), "knowledge_base_categories/"));
    }

    // ------------------------------------------------------------ topics

    @GetMapping({"/topics/{category_id}/list/"})
    @Operation(summary = "List topics of a category (?search, ?is_active, ?page, ?page_size)")
    public ResponseEntity<Object> listTopics(@PathVariable("category_id") Long categoryId, HttpServletRequest request) {
        return topicPage(categoryId, request);
    }

    @GetMapping("/topics/")
    @Operation(summary = "List topics without a category (always empty, as in the Django API)")
    public ResponseEntity<Object> listTopicsNoCategory(HttpServletRequest request) {
        return topicPage(null, request);
    }

    private ResponseEntity<Object> topicPage(Long categoryId, HttpServletRequest request) {
        Specification<KnowledgeBaseTopic> byCategory = (root, q, cb) -> categoryId == null
                ? cb.disjunction() : cb.equal(root.get("category").get("id"), categoryId);
        Specification<KnowledgeBaseTopic> spec = byCategory
                .and(Specs.bool(request, "is_active", "isActive"))
                .and(Specs.search(request, "title", "description"));
        return Crud.page(topics, spec, Crud.NEWEST_FIRST, request, mapper::kbTopic);
    }

    @PostMapping({"/topics/", "/topics/{category_id}/list/"})
    @Operation(summary = "Create a topic", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = TopicBody.class))))
    public ResponseEntity<Object> createTopic(RequestData data) {
        KnowledgeBaseTopic t = new KnowledgeBaseTopic();
        applyTopic(t, data, false);
        topics.save(t);
        return ApiResponse.admin(201, "Knowledge base topic created successfully.", mapper.kbTopic(t));
    }

    @GetMapping("/topics/{pk}/")
    @Operation(summary = "Retrieve a topic")
    public ResponseEntity<Object> getTopic(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Knowledge base topic retrieved successfully.",
                mapper.kbTopic(Crud.get(topics, pk)));
    }

    @RequestMapping(value = "/topics/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a topic (PUT = full, PATCH = partial)", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = TopicBody.class))))
    public ResponseEntity<Object> updateTopic(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        KnowledgeBaseTopic t = Crud.get(topics, pk);
        applyTopic(t, data, Crud.isPartial(request));
        topics.save(t);
        return ApiResponse.admin(200, "Knowledge base topic updated successfully.", mapper.kbTopic(t));
    }

    @DeleteMapping("/topics/{pk}/")
    @Operation(summary = "Delete a topic")
    public ResponseEntity<Object> deleteTopic(@PathVariable Long pk) {
        Crud.get(topics, pk);
        cascade.delete(pk,
                "delete from KnowledgeBaseTopicLike l where l.topic.id = :id",
                "delete from KnowledgeBaseTopic t where t.id = :id");
        return ApiResponse.admin(200, "Knowledge base topic deleted successfully.");
    }

    @RequestMapping(value = "/topics/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleTopic(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(topics, pk, data, "Knowledge base topic status updated successfully.");
    }

    private void applyTopic(KnowledgeBaseTopic t, RequestData data, boolean partial) {
        FieldErrors e = new FieldErrors();
        String title = e.string(data, "title", true, false, 255, partial);
        String description = e.string(data, "description", false, true, 0, partial);
        KnowledgeBaseCategory category = e.fk(data, "category", categories, true, false, partial);
        e.throwIfAny();
        if (title != null) {
            t.setTitle(title);
        }
        if (data.has("description")) {
            t.setDescription(description);
        }
        if (category != null) {
            t.setCategory(category);
        }
    }
}
