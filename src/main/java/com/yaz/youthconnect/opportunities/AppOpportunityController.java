package com.yaz.youthconnect.opportunities;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Crud;
import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.common.Pagination;
import com.yaz.youthconnect.common.Specs;
import com.yaz.youthconnect.security.CurrentUser;
import com.yaz.youthconnect.users.User;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Mobile app opportunities: jobs (with pins), scholarships and NGO grants. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "App - Opportunities")
public class AppOpportunityController {

    private final JobRepository jobs;
    private final JobBookmarkRepository bookmarks;
    private final ScholarshipRepository scholarships;
    private final NgoGrantRepository grants;
    private final MediaStorage media;

    public AppOpportunityController(JobRepository jobs, JobBookmarkRepository bookmarks,
                                    ScholarshipRepository scholarships, NgoGrantRepository grants,
                                    MediaStorage media) {
        this.jobs = jobs;
        this.bookmarks = bookmarks;
        this.scholarships = scholarships;
        this.grants = grants;
        this.media = media;
    }

    private static <E extends Opportunity> Specification<E> active() {
        return (r, q, cb) -> cb.isTrue(r.get("isActive"));
    }

    @GetMapping("/jobs/")
    @Operation(summary = "Active jobs, pinned first then newest (?is_trending, ?search, ?page, ?page_size)")
    public ResponseEntity<Object> jobs(HttpServletRequest request) {
        User user = CurrentUser.get();
        Set<Long> pinned = bookmarks.findJobIdsBookmarkedBy(user.getId());
        List<Job> all = new ArrayList<>(jobs.findAll(JobsSpec.filters(request)));
        all.sort(Comparator.comparing((Job j) -> pinned.contains(j.getId())).reversed()
                .thenComparing(Job::getCreatedAt, Comparator.reverseOrder()));
        return Pagination.response(Pagination.paginate(all, request), j -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", j.getId());
            m.put("title", j.getTitle());
            m.put("description", j.getDescription());
            m.put("apply_link", j.getApplyLink());
            m.put("learn_more_link", j.getLearnMoreLink());
            m.put("logo", media.url(j.getLogo()));
            m.put("is_trending", j.isTrending());
            m.put("is_bookmarked", pinned.contains(j.getId()));
            m.put("created_at", Json.dt(j.getCreatedAt()));
            return m;
        });
    }

    /** Filters for /jobs/. */
    static final class JobsSpec {
        private JobsSpec() {
        }

        static Specification<Job> filters(HttpServletRequest request) {
            return AppOpportunityController.<Job>active()
                    .and(Specs.bool(request, "is_trending", "isTrending"))
                    .and(Specs.search(request, "title"));
        }
    }

    @PostMapping("/jobs/bookmarks/{job_id}/")
    @Operation(summary = "Pin a job, or unpin it if already pinned")
    public ResponseEntity<Object> pin(@PathVariable("job_id") Long jobId) {
        User user = CurrentUser.get();
        Optional<Job> job = jobs.findById(jobId).filter(Job::isActive);
        if (job.isEmpty()) {
            return ApiResponse.error(404, "Job not found.");
        }
        Optional<JobBookmark> existing = bookmarks.findByUserIdAndJobId(user.getId(), jobId);
        if (existing.isPresent()) {
            bookmarks.delete(existing.get());
            return ApiResponse.ok("Job unpinned successfully.");
        }
        JobBookmark b = new JobBookmark();
        b.setUser(user);
        b.setJob(job.get());
        bookmarks.save(b);
        return ApiResponse.success(201).message("Job pinned successfully.").build();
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
        m.put("created_at", Json.dt(f.getCreatedAt()));
        return m;
    }

    @GetMapping("/scholarships/")
    @Operation(summary = "Active scholarships, newest first (?search, ?page, ?page_size)")
    public ResponseEntity<Object> scholarships(HttpServletRequest request) {
        CurrentUser.get();
        return Crud.page(scholarships, AppOpportunityController.<Scholarship>active()
                .and(Specs.search(request, "title")), Crud.NEWEST_FIRST, request, this::funded);
    }

    @GetMapping("/ngo-grants/")
    @Operation(summary = "Active NGO grants, newest first (?search, ?page, ?page_size)")
    public ResponseEntity<Object> grants(HttpServletRequest request) {
        CurrentUser.get();
        return Crud.page(grants, AppOpportunityController.<NgoGrant>active()
                .and(Specs.search(request, "title")), Crud.NEWEST_FIRST, request, this::funded);
    }
}
