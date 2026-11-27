package com.yaz.youthconnect.opportunities;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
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
import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.common.Specs;
import com.yaz.youthconnect.security.AdminModule;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Jobs, scholarships and NGO grants (module "opportunity_management"). */
@RestController
@RequestMapping("/api/v1/admin")
@AdminModule("opportunity_management")
@Tag(name = "Admin - Opportunities")
public class AdminOpportunityController {

    record JobBody(String title, String description, String apply_link, String learn_more_link,
                   @Schema(type = "string", format = "binary") String logo, Boolean is_trending) {
    }

    record FundedBody(String title, String description, @Schema(example = "1500.00") String amount,
                      @Schema(example = "2026-12-31") String deadline, String apply_link, String learn_more_link,
                      @Schema(type = "string", format = "binary") String logo) {
    }

    record ToggleBody(Boolean is_active) {
    }

    record TrendingBody(Boolean is_trending) {
    }

    private final JobRepository jobs;
    private final ScholarshipRepository scholarships;
    private final NgoGrantRepository grants;
    private final MediaStorage media;
    private final Cascade cascade;

    public AdminOpportunityController(JobRepository jobs, ScholarshipRepository scholarships,
                                      NgoGrantRepository grants, MediaStorage media, Cascade cascade) {
        this.jobs = jobs;
        this.scholarships = scholarships;
        this.grants = grants;
        this.media = media;
        this.cascade = cascade;
    }

    // ------------------------------------------------------------ serializers

    private Map<String, Object> job(Job j) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", j.getId());
        m.put("title", j.getTitle());
        m.put("description", j.getDescription());
        m.put("apply_link", j.getApplyLink());
        m.put("learn_more_link", j.getLearnMoreLink());
        m.put("logo", media.url(j.getLogo()));
        m.put("is_trending", j.isTrending());
        m.put("is_active", j.isActive());
        m.put("created_at", Json.dt(j.getCreatedAt()));
        return m;
    }

    private Map<String, Object> funded(Opportunity.Funded f) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", f.getId());
        m.put("title", f.getTitle());
        m.put("description", f.getDescription());
        m.put("amount", Json.decimal(f.getAmount(), 2));
        m.put("deadline", Json.date(f.getDeadline()));
        m.put("apply_link", f.getApplyLink());
        m.put("learn_more_link", f.getLearnMoreLink());
        m.put("logo", media.url(f.getLogo()));
        m.put("is_active", f.isActive());
        m.put("created_at", Json.dt(f.getCreatedAt()));
        return m;
    }

    // ------------------------------------------------------------ shared write logic

    /** Applies the common fields; replaces (and deletes) the old logo file like the Django signals. */
    private void apply(Opportunity o, RequestData d, FieldErrors e, String uploadTo) {
        String title = e.string(d, "title", false, true, 255, true);
        String description = e.string(d, "description", false, true, 0, true);
        String apply = e.string(d, "apply_link", false, true, 255, true);
        String learn = e.string(d, "learn_more_link", false, true, 255, true);
        FieldErrors.ImageUpdate logo = e.imageUpdate(d, "logo");
        e.throwIfAny();
        if (d.has("title")) {
            o.setTitle(title);
        }
        if (d.has("description")) {
            o.setDescription(description);
        }
        if (d.has("apply_link")) {
            o.setApplyLink(apply);
        }
        if (d.has("learn_more_link")) {
            o.setLearnMoreLink(learn);
        }
        if (logo.change()) {
            String old = o.getLogo();
            o.setLogo(media.apply(logo, old, uploadTo));
            if (old != null && !old.equals(o.getLogo())) {
                media.delete(old);
            }
        }
    }

    private void applyFunded(Opportunity.Funded f, RequestData d, String uploadTo) {
        FieldErrors e = new FieldErrors();
        BigDecimal amount = e.decimal(d, "amount", 10, 2, false, true);
        LocalDate deadline = e.date(d, "deadline", false, true, true);
        apply(f, d, e, uploadTo);
        if (d.has("amount")) {
            f.setAmount(amount);
        }
        if (d.has("deadline")) {
            f.setDeadline(deadline);
        }
    }

    private <E extends Opportunity> ResponseEntity<Object> list(JpaSpecificationExecutor<E> repo,
                                                               HttpServletRequest request,
                                                               java.util.function.Function<E, ?> mapper) {
        return Crud.page(repo, Specs.<E>bool(request, "is_active", "isActive")
                .and(Specs.search(request, "title", "description")), Crud.NEWEST_FIRST, request, mapper);
    }

    private <E extends Opportunity> ResponseEntity<Object> delete(JpaRepository<E, Long> repo, Long pk,
                                                                 String message, String... cascadeSteps) {
        E entity = Crud.get(repo, pk);
        String logo = entity.getLogo();
        if (cascadeSteps.length > 0) {
            cascade.delete(pk, cascadeSteps);
        } else {
            repo.delete(entity);
        }
        media.delete(logo);
        return ApiResponse.admin(200, message);
    }

    private static <E> E create(Supplier<E> factory) {
        return factory.get();
    }

    // ------------------------------------------------------------ jobs

    @GetMapping("/jobs/")
    @Operation(summary = "List jobs (?search, ?is_active, ?page, ?page_size)")
    public ResponseEntity<Object> listJobs(HttpServletRequest request) {
        return list(jobs, request, this::job);
    }

    @PostMapping("/jobs/")
    @Operation(summary = "Create a job", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = JobBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = JobBody.class))}))
    public ResponseEntity<Object> createJob(RequestData data) {
        Job j = create(Job::new);
        applyJob(j, data);
        jobs.save(j);
        return ApiResponse.admin(201, "Job created successfully.", job(j));
    }

    @GetMapping("/jobs/{pk}/")
    @Operation(summary = "Retrieve a job")
    public ResponseEntity<Object> getJob(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Job retrieved successfully.", job(Crud.get(jobs, pk)));
    }

    @RequestMapping(value = "/jobs/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a job", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = JobBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = JobBody.class))}))
    public ResponseEntity<Object> updateJob(@PathVariable Long pk, RequestData data) {
        Job j = Crud.get(jobs, pk);
        applyJob(j, data);
        jobs.save(j);
        return ApiResponse.admin(200, "Job updated successfully.", job(j));
    }

    private void applyJob(Job j, RequestData data) {
        FieldErrors e = new FieldErrors();
        Boolean trending = e.bool(data, "is_trending");
        apply(j, data, e, "job_files/");
        if (trending != null) {
            j.setTrending(trending);
        }
    }

    @DeleteMapping("/jobs/{pk}/")
    @Operation(summary = "Delete a job (and its bookmarks)")
    public ResponseEntity<Object> deleteJob(@PathVariable Long pk) {
        return delete(jobs, pk, "Job deleted successfully.",
                "delete from JobBookmark b where b.job.id = :id",
                "delete from Job j where j.id = :id");
    }

    @RequestMapping(value = "/jobs/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleJob(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(jobs, pk, data, "Job status updated successfully.");
    }

    @RequestMapping(value = "/jobs/trending/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_trending", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = TrendingBody.class))))
    public ResponseEntity<Object> toggleTrending(@PathVariable Long pk, RequestData data) {
        Job j = Crud.get(jobs, pk);
        FieldErrors e = new FieldErrors();
        Boolean trending = e.bool(data, "is_trending");
        e.throwIfAny();
        if (trending != null) {
            j.setTrending(trending);
            jobs.save(j);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", j.getId());
        body.put("is_trending", j.isTrending());
        return ApiResponse.admin(200, "Job trending status updated successfully.", body);
    }

    // ------------------------------------------------------------ scholarships

    @GetMapping("/scholarships/")
    @Operation(summary = "List scholarships (?search, ?is_active, ?page, ?page_size)")
    public ResponseEntity<Object> listScholarships(HttpServletRequest request) {
        return list(scholarships, request, this::funded);
    }

    @PostMapping("/scholarships/")
    @Operation(summary = "Create a scholarship", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = FundedBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = FundedBody.class))}))
    public ResponseEntity<Object> createScholarship(RequestData data) {
        Scholarship s = new Scholarship();
        applyFunded(s, data, "scholarship_files/");
        scholarships.save(s);
        return ApiResponse.admin(201, "Scholarship created successfully.", funded(s));
    }

    @GetMapping("/scholarships/{pk}/")
    @Operation(summary = "Retrieve a scholarship")
    public ResponseEntity<Object> getScholarship(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Scholarship retrieved successfully.", funded(Crud.get(scholarships, pk)));
    }

    @RequestMapping(value = "/scholarships/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a scholarship", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = FundedBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = FundedBody.class))}))
    public ResponseEntity<Object> updateScholarship(@PathVariable Long pk, RequestData data) {
        Scholarship s = Crud.get(scholarships, pk);
        applyFunded(s, data, "scholarship_files/");
        scholarships.save(s);
        return ApiResponse.admin(200, "Scholarship updated successfully.", funded(s));
    }

    @DeleteMapping("/scholarships/{pk}/")
    @Operation(summary = "Delete a scholarship")
    public ResponseEntity<Object> deleteScholarship(@PathVariable Long pk) {
        return delete(scholarships, pk, "Scholarship deleted successfully.");
    }

    @RequestMapping(value = "/scholarships/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleScholarship(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(scholarships, pk, data, "Scholarship status updated successfully.");
    }

    // ------------------------------------------------------------ NGO grants

    @GetMapping("/ngo-grants/")
    @Operation(summary = "List NGO grants (?search, ?is_active, ?page, ?page_size)")
    public ResponseEntity<Object> listGrants(HttpServletRequest request) {
        return list(grants, request, this::funded);
    }

    @PostMapping("/ngo-grants/")
    @Operation(summary = "Create an NGO grant", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = FundedBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = FundedBody.class))}))
    public ResponseEntity<Object> createGrant(RequestData data) {
        NgoGrant g = new NgoGrant();
        applyFunded(g, data, "ngo_grant_files/");
        grants.save(g);
        return ApiResponse.admin(201, "NGO Grant created successfully.", funded(g));
    }

    @GetMapping("/ngo-grants/{pk}/")
    @Operation(summary = "Retrieve an NGO grant")
    public ResponseEntity<Object> getGrant(@PathVariable Long pk) {
        return ApiResponse.admin(200, "NGO Grant retrieved successfully.", funded(Crud.get(grants, pk)));
    }

    @RequestMapping(value = "/ngo-grants/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update an NGO grant", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = FundedBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = FundedBody.class))}))
    public ResponseEntity<Object> updateGrant(@PathVariable Long pk, RequestData data) {
        NgoGrant g = Crud.get(grants, pk);
        applyFunded(g, data, "ngo_grant_files/");
        grants.save(g);
        return ApiResponse.admin(200, "NGO Grant updated successfully.", funded(g));
    }

    @DeleteMapping("/ngo-grants/{pk}/")
    @Operation(summary = "Delete an NGO grant")
    public ResponseEntity<Object> deleteGrant(@PathVariable Long pk) {
        return delete(grants, pk, "NGO Grant deleted successfully.");
    }

    @RequestMapping(value = "/ngo-grants/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleGrant(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(grants, pk, data, "NGO Grant status updated successfully.");
    }
}
