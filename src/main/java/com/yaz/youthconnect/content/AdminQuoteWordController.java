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

/** Quotes (module "quote_management") and words (module "word_management"). */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminQuoteWordController {

    record QuoteBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String text, String author) {
    }

    record WordBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name, String description,
                    Boolean is_active) {
    }

    record ToggleBody(Boolean is_active) {
    }

    private final QuoteRepository quotes;
    private final WordRepository words;
    private final ContentMapper mapper;
    private final Cascade cascade;

    public AdminQuoteWordController(QuoteRepository quotes, WordRepository words, ContentMapper mapper,
                                    Cascade cascade) {
        this.quotes = quotes;
        this.words = words;
        this.mapper = mapper;
        this.cascade = cascade;
    }

    // ------------------------------------------------------------ quotes

    @Tag(name = "Admin - Quotes")
    @AdminModule("quote_management")
    @GetMapping("/quotes/")
    @Operation(summary = "List quotes (?search, ?is_active, ?page, ?page_size)")
    public ResponseEntity<Object> listQuotes(HttpServletRequest request) {
        return Crud.page(quotes, Specs.<Quote>bool(request, "is_active", "isActive")
                .and(Specs.search(request, "text", "author")), Crud.NEWEST_FIRST, request, mapper::quote);
    }

    @Tag(name = "Admin - Quotes")
    @AdminModule("quote_management")
    @PostMapping("/quotes/")
    @Operation(summary = "Create a quote", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = QuoteBody.class))))
    public ResponseEntity<Object> createQuote(RequestData data) {
        Quote q = new Quote();
        applyQuote(q, data, false);
        quotes.save(q);
        return ApiResponse.admin(201, "Quote created successfully.", mapper.quote(q));
    }

    @Tag(name = "Admin - Quotes")
    @AdminModule("quote_management")
    @GetMapping("/quotes/{pk}/")
    @Operation(summary = "Retrieve a quote")
    public ResponseEntity<Object> getQuote(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Quote retrieved successfully.", mapper.quote(Crud.get(quotes, pk)));
    }

    @Tag(name = "Admin - Quotes")
    @AdminModule("quote_management")
    @RequestMapping(value = "/quotes/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a quote", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = QuoteBody.class))))
    public ResponseEntity<Object> updateQuote(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        Quote q = Crud.get(quotes, pk);
        applyQuote(q, data, Crud.isPartial(request));
        quotes.save(q);
        return ApiResponse.admin(200, "Quote updated successfully.", mapper.quote(q));
    }

    @Tag(name = "Admin - Quotes")
    @AdminModule("quote_management")
    @DeleteMapping("/quotes/{pk}/")
    @Operation(summary = "Delete a quote")
    public ResponseEntity<Object> deleteQuote(@PathVariable Long pk) {
        Crud.get(quotes, pk);
        cascade.delete(pk,
                "delete from QuoteLike l where l.quote.id = :id",
                "delete from QuoteBookmark b where b.quote.id = :id",
                "delete from Quote q where q.id = :id");
        return ApiResponse.admin(200, "Quote deleted successfully.");
    }

    @Tag(name = "Admin - Quotes")
    @AdminModule("quote_management")
    @RequestMapping(value = "/quotes/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleQuote(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(quotes, pk, data, "Quote status updated successfully.");
    }

    private void applyQuote(Quote q, RequestData data, boolean partial) {
        FieldErrors e = new FieldErrors();
        String text = e.string(data, "text", true, false, 0, partial);
        String author = e.string(data, "author", false, true, 255, partial);
        e.throwIfAny();
        if (text != null) {
            q.setText(text);
        }
        if (data.has("author")) {
            q.setAuthor(author);
        }
    }

    // ------------------------------------------------------------ words

    @Tag(name = "Admin - Words")
    @AdminModule("word_management")
    @GetMapping("/words/")
    @Operation(summary = "List words (?search, ?is_active, ?page, ?page_size)")
    public ResponseEntity<Object> listWords(HttpServletRequest request) {
        return Crud.page(words, Specs.<Word>bool(request, "is_active", "isActive")
                .and(Specs.search(request, "name", "description")), Crud.NEWEST_FIRST, request, mapper::word);
    }

    @Tag(name = "Admin - Words")
    @AdminModule("word_management")
    @PostMapping("/words/")
    @Operation(summary = "Create a word", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = WordBody.class))))
    public ResponseEntity<Object> createWord(RequestData data) {
        Word w = new Word();
        applyWord(w, data, false);
        words.save(w);
        return ApiResponse.admin(201, "Word created successfully.", mapper.word(w));
    }

    @Tag(name = "Admin - Words")
    @AdminModule("word_management")
    @GetMapping("/words/{pk}/")
    @Operation(summary = "Retrieve a word")
    public ResponseEntity<Object> getWord(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Word retrieved successfully.", mapper.word(Crud.get(words, pk)));
    }

    @Tag(name = "Admin - Words")
    @AdminModule("word_management")
    @RequestMapping(value = "/words/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a word", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = WordBody.class))))
    public ResponseEntity<Object> updateWord(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        Word w = Crud.get(words, pk);
        applyWord(w, data, Crud.isPartial(request));
        words.save(w);
        return ApiResponse.admin(200, "Word updated successfully.", mapper.word(w));
    }

    @Tag(name = "Admin - Words")
    @AdminModule("word_management")
    @DeleteMapping("/words/{pk}/")
    @Operation(summary = "Delete a word")
    public ResponseEntity<Object> deleteWord(@PathVariable Long pk) {
        words.delete(Crud.get(words, pk));
        return ApiResponse.admin(200, "Word deleted successfully.");
    }

    @Tag(name = "Admin - Words")
    @AdminModule("word_management")
    @RequestMapping(value = "/words/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleWord(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(words, pk, data, "Word status updated successfully.");
    }

    private void applyWord(Word w, RequestData data, boolean partial) {
        FieldErrors e = new FieldErrors();
        String name = e.string(data, "name", true, false, 255, partial);
        String description = e.string(data, "description", false, true, 0, partial);
        Boolean active = e.bool(data, "is_active");
        e.throwIfAny();
        if (name != null) {
            w.setName(name);
        }
        if (data.has("description")) {
            w.setDescription(description);
        }
        if (active != null) {
            w.setActive(active);
        }
    }
}
