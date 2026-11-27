package com.yaz.youthconnect.staff;

import java.time.Instant;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.content.QuoteRepository;
import com.yaz.youthconnect.courses.CourseRepository;
import com.yaz.youthconnect.locations.ServiceLocatorRepository;
import com.yaz.youthconnect.opportunities.Job;
import com.yaz.youthconnect.opportunities.JobRepository;
import com.yaz.youthconnect.opportunities.Scholarship;
import com.yaz.youthconnect.opportunities.ScholarshipRepository;
import com.yaz.youthconnect.security.SuperuserOnly;
import com.yaz.youthconnect.users.UserRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Admin dashboard (superuser only). */
@RestController
@RequestMapping("/api/v1/admin")
@SuperuserOnly
@Tag(name = "Admin - Dashboard")
public class AdminDashboardController {

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct",
            "Nov", "Dec"};

    private final UserRepository users;
    private final CourseRepository courses;
    private final QuoteRepository quotes;
    private final ServiceLocatorRepository locators;
    private final JobRepository jobs;
    private final ScholarshipRepository scholarships;

    public AdminDashboardController(UserRepository users, CourseRepository courses, QuoteRepository quotes,
                                    ServiceLocatorRepository locators, JobRepository jobs,
                                    ScholarshipRepository scholarships) {
        this.users = users;
        this.courses = courses;
        this.quotes = quotes;
        this.locators = locators;
        this.jobs = jobs;
        this.scholarships = scholarships;
    }

    private static <E> Specification<E> active() {
        return (r, q, cb) -> cb.isTrue(r.get("isActive"));
    }

    @GetMapping("/dashboard/")
    @Operation(summary = "Summary cards and monthly job / scholarship charts (?year, ?chart_type=all|jobs|scholarships)")
    public ResponseEntity<Object> dashboard(HttpServletRequest request) {
        int currentYear = Year.now(ZoneOffset.UTC).getValue();
        String rawYear = request.getParameter("year");
        int year;
        try {
            year = rawYear == null || rawYear.isEmpty() ? currentYear : Integer.parseInt(rawYear.trim());
        } catch (NumberFormatException e) {
            return ApiResponse.error(400, "Invalid year parameter. Please provide a valid year.");
        }
        String chartType = request.getParameter("chart_type") == null ? "all" : request.getParameter("chart_type");
        boolean jobsChart = chartType.equals("jobs") || chartType.equals("all");
        boolean scholarshipsChart = chartType.equals("scholarships") || chartType.equals("all");

        Map<String, Object> cards = new LinkedHashMap<>();
        cards.put("total_users", users.count((r, q, cb) -> cb.isTrue(r.get("isActive"))));
        cards.put("total_courses", courses.count(active()));
        cards.put("total_quotes", quotes.count(active()));
        cards.put("total_service_locators", locators.count(active()));

        List<Job> activeJobs = jobs.findAll(AdminDashboardController.<Job>active());
        List<Scholarship> activeScholarships = scholarships.findAll(AdminDashboardController.<Scholarship>active());

        Map<String, Object> jobChart = new LinkedHashMap<>();
        jobChart.put("title", "Total Jobs");
        jobChart.put("data", jobsChart ? monthly(activeJobs, Job::getCreatedAt, year) : List.of());
        jobChart.put("year", jobsChart ? year : currentYear);
        jobChart.put("type", "line");
        jobChart.put("updated", jobsChart);

        Map<String, Object> scholarshipChart = new LinkedHashMap<>();
        scholarshipChart.put("title", "Total Scholarships");
        scholarshipChart.put("data", scholarshipsChart
                ? monthly(activeScholarships, Scholarship::getCreatedAt, year) : List.of());
        scholarshipChart.put("year", scholarshipsChart ? year : currentYear);
        scholarshipChart.put("type", "bar");
        scholarshipChart.put("updated", scholarshipsChart);

        Map<String, Object> charts = new LinkedHashMap<>();
        charts.put("total_jobs", jobChart);
        charts.put("total_scholarships", scholarshipChart);

        TreeSet<Integer> years = new TreeSet<>(java.util.Comparator.reverseOrder());
        activeJobs.forEach(j -> years.add(yearOf(j.getCreatedAt())));
        activeScholarships.forEach(s -> years.add(yearOf(s.getCreatedAt())));
        years.add(currentYear);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("summary_cards", cards);
        data.put("charts", charts);
        data.put("selected_year", year);
        data.put("chart_type", chartType);
        data.put("available_years", new ArrayList<>(years));
        return ApiResponse.ok("Admin dashboard data retrieved successfully.", data);
    }

    private static <E> List<Map<String, Object>> monthly(List<E> items, Function<E, Instant> createdAt, int year) {
        int[] counts = new int[12];
        for (E item : items) {
            var t = createdAt.apply(item).atOffset(ZoneOffset.UTC);
            if (t.getYear() == year) {
                counts[t.getMonthValue() - 1]++;
            }
        }
        List<Map<String, Object>> data = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("month", MONTHS[i]);
            m.put("count", counts[i]);
            data.add(m);
        }
        return data;
    }

    private static int yearOf(Instant t) {
        return t.atOffset(ZoneOffset.UTC).getYear();
    }
}
