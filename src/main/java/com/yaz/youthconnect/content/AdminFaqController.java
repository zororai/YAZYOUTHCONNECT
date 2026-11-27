package com.yaz.youthconnect.content;

import jakarta.servlet.http.HttpServletRequest;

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
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.common.Specs;
import com.yaz.youthconnect.security.AdminModule;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

/** FAQ categories and FAQs (module "faq_management"). */
@RestController
@RequestMapping("/api/v1/admin")
@AdminModule("faq_management")
@Tag(name = "Admin - FAQs")
public class AdminFaqController {

    record CategoryBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name) {
    }

    record FaqBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String question,
                   @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String answer,
                   @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Long category, Boolean is_active) {
    }

    record ToggleBody(Boolean is_active) {
    }

    private final FaqCategoryRepository categories;
    private final FaqRepository faqs;
    private final ContentMapper mapper;
    private final Cascade cascade;

    public AdminFaqController(FaqCategoryRepository categories, FaqRepository faqs, ContentMapper mapper,
                              Cascade cascade) {
        this.categories = categories;
        this.faqs = faqs;
        this.mapper = mapper;
        this.cascade = cascade;
    }

    // ------------------------------------------------------------ categories

    @GetMapping("/faqs-categories/")
    @Operation(summary = "List FAQ categories (?search, ?is_active, ?start_date, ?end_date, ?page, ?page_size)")
    public ResponseEntity<Object> listCategories(HttpServletRequest request) {
        return Crud.page(categories, Specs.<FaqCategory>bool(request, "is_active", "isActive")
                        .and(Specs.search(request, "name")).and(Specs.createdBetween(request)),
                Crud.NEWEST_FIRST, request, mapper::faqCategory);
    }

    @PostMapping("/faqs-categories/")
    @Operation(summary = "Create an FAQ category", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = CategoryBody.class))))
    public ResponseEntity<Object> createCategory(RequestData data) {
        FaqCategory c = new FaqCategory();
        applyCategory(c, data, false);
        categories.save(c);
        return ApiResponse.admin(201, "FAQ category created successfully.", mapper.faqCategory(c));
    }

    @GetMapping("/faqs-categories/{pk}/")
    @Operation(summary = "Retrieve an FAQ category")
    public ResponseEntity<Object> getCategory(@PathVariable Long pk) {
        return ApiResponse.admin(200, "FAQ category retrieved successfully.",
                mapper.faqCategory(Crud.get(categories, pk)));
    }

    @RequestMapping(value = "/faqs-categories/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update an FAQ category", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = CategoryBody.class))))
    public ResponseEntity<Object> updateCategory(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        FaqCategory c = Crud.get(categories, pk);
        applyCategory(c, data, Crud.isPartial(request));
        categories.save(c);
        return ApiResponse.admin(200, "FAQ category updated successfully.", mapper.faqCategory(c));
    }

    @DeleteMapping("/faqs-categories/{pk}/")
    @Operation(summary = "Delete an FAQ category and its FAQs")
    public ResponseEntity<Object> deleteCategory(@PathVariable Long pk) {
        Crud.get(categories, pk);
        cascade.delete(pk,
                "delete from Faq f where f.category.id = :id",
                "delete from FaqCategory c where c.id = :id");
        return ApiResponse.admin(200, "FAQ category deleted successfully.");
    }

    @RequestMapping(value = "/faqs-categories/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleCategory(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(categories, pk, data, "FAQ category status updated successfully.");
    }

    private void applyCategory(FaqCategory c, RequestData data, boolean partial) {
        FieldErrors e = new FieldErrors();
        String name = e.string(data, "name", true, false, 255, partial);
        e.throwIfAny();
        if (name != null) {
            c.setName(name);
        }
    }

    // ------------------------------------------------------------ FAQs

    @GetMapping("/faqs/")
    @Operation(summary = "List FAQs (?search, ?is_active, ?category_id, ?page, ?page_size)")
    public ResponseEntity<Object> listFaqs(HttpServletRequest request) {
        return Crud.page(faqs, Specs.<Faq>bool(request, "is_active", "isActive")
                        .and(Specs.fk(request, "category_id", "category", categories::existsById))
                        .and(Specs.search(request, "question", "answer")),
                Crud.NEWEST_FIRST, request, mapper::faq);
    }

    @PostMapping("/faqs/")
    @Operation(summary = "Create an FAQ", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = FaqBody.class))))
    public ResponseEntity<Object> createFaq(RequestData data) {
        Faq f = new Faq();
        applyFaq(f, data, false);
        faqs.save(f);
        return ApiResponse.admin(201, "FAQ created successfully.", mapper.faq(f));
    }

    @GetMapping("/faqs/{pk}/")
    @Operation(summary = "Retrieve an FAQ")
    public ResponseEntity<Object> getFaq(@PathVariable Long pk) {
        return ApiResponse.admin(200, "FAQ retrieved successfully.", mapper.faq(Crud.get(faqs, pk)));
    }

    @RequestMapping(value = "/faqs/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update an FAQ", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = FaqBody.class))))
    public ResponseEntity<Object> updateFaq(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        Faq f = Crud.get(faqs, pk);
        applyFaq(f, data, Crud.isPartial(request));
        faqs.save(f);
        return ApiResponse.admin(200, "FAQ updated successfully.", mapper.faq(f));
    }

    @DeleteMapping("/faqs/{pk}/")
    @Operation(summary = "Delete an FAQ")
    public ResponseEntity<Object> deleteFaq(@PathVariable Long pk) {
        faqs.delete(Crud.get(faqs, pk));
        return ApiResponse.admin(200, "FAQ deleted successfully.");
    }

    @RequestMapping(value = "/faqs/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleFaq(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(faqs, pk, data, "FAQ status updated successfully.");
    }

    private void applyFaq(Faq f, RequestData data, boolean partial) {
        FieldErrors e = new FieldErrors();
        String question = e.string(data, "question", true, false, 0, partial);
        String answer = e.string(data, "answer", true, false, 0, partial);
        FaqCategory category = e.fk(data, "category", categories, true, false, partial);
        Boolean active = e.bool(data, "is_active");
        e.throwIfAny();
        if (question != null) {
            f.setQuestion(question);
        }
        if (answer != null) {
            f.setAnswer(answer);
        }
        if (category != null) {
            f.setCategory(category);
        }
        if (active != null) {
            f.setActive(active);
        }
    }
}
