package com.yaz.youthconnect.courses;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiException;
import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Crud;
import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.common.Specs;
import com.yaz.youthconnect.security.CurrentUser;
import com.yaz.youthconnect.users.User;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Mobile app learning: courses, modules, quizzes, progress and certificates. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "App - Courses")
public class AppCourseController {

    record AnswerBody(Long question_id, Long selected_option_id) {
    }

    record SubmitBody(@Schema(allowableValues = {"course", "module"}, requiredMode = Schema.RequiredMode.REQUIRED)
                      String quiz_type, Long course_id, Long module_id,
                      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AnswerBody> answers) {
    }

    private final CourseRepository courses;
    private final CourseModuleRepository modules;
    private final CourseQuizQuestionRepository courseQuestions;
    private final ModuleQuizQuestionRepository moduleQuestions;
    private final UserQuizAttemptRepository attempts;
    private final UserQuizQuestionHistoryRepository history;
    private final UserCourseProgressRepository courseProgress;
    private final UserModuleProgressRepository moduleProgress;
    private final CourseCertificateRepository certificates;
    private final CourseQuizService quizService;
    private final CertificatePdfService pdf;
    private final CourseMapper mapper;

    public AppCourseController(CourseRepository courses, CourseModuleRepository modules,
                               CourseQuizQuestionRepository courseQuestions,
                               ModuleQuizQuestionRepository moduleQuestions, UserQuizAttemptRepository attempts,
                               UserQuizQuestionHistoryRepository history, UserCourseProgressRepository courseProgress,
                               UserModuleProgressRepository moduleProgress, CourseCertificateRepository certificates,
                               CourseQuizService quizService, CertificatePdfService pdf, CourseMapper mapper) {
        this.courses = courses;
        this.modules = modules;
        this.courseQuestions = courseQuestions;
        this.moduleQuestions = moduleQuestions;
        this.attempts = attempts;
        this.history = history;
        this.courseProgress = courseProgress;
        this.moduleProgress = moduleProgress;
        this.certificates = certificates;
        this.quizService = quizService;
        this.pdf = pdf;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------ courses

    @GetMapping("/courses/")
    @Operation(summary = "Active courses (?search, ?page, ?page_size)")
    public ResponseEntity<Object> courses(HttpServletRequest request) {
        CurrentUser.get();
        Specification<Course> active = (r, q, cb) -> cb.isTrue(r.get("isActive"));
        return Crud.wrappedPage(courses, active.and(Specs.search(request, "title", "description")),
                Crud.NEWEST_FIRST, request, mapper::appCourseRow, "Courses retrieved successfully.");
    }

    @GetMapping("/courses/{pk}/")
    @Operation(summary = "Course details with modules")
    public ResponseEntity<Object> course(@PathVariable Long pk) {
        CurrentUser.get();
        Course c = courses.findByIdAndIsActiveTrue(pk).orElseThrow(ApiException::notFound);
        return ApiResponse.admin(200, "Course details retrieved successfully.", mapper.appCourse(c));
    }

    @GetMapping("/courses/{course_id}/modules/")
    @Operation(summary = "Active modules of an active course (?search, ?page, ?page_size)")
    public ResponseEntity<Object> modules(@PathVariable("course_id") Long courseId, HttpServletRequest request) {
        CurrentUser.get();
        if (courses.findByIdAndIsActiveTrue(courseId).isEmpty()) {
            return ApiResponse.error(404, "Course not found.");
        }
        Specification<CourseModule> spec = ((Specification<CourseModule>) (r, q, cb) -> cb.and(
                cb.equal(r.get("course").get("id"), courseId), cb.isTrue(r.get("isActive"))))
                .and(Specs.search(request, "title", "description"));
        return Crud.wrappedPage(modules, spec, AdminCourseController.MODULE_ORDER, request, mapper::appModule,
                "Course modules retrieved successfully.");
    }

    // ------------------------------------------------------------ quizzes

    @GetMapping("/courses/{course_id}/quiz/")
    @Operation(summary = "15 unseen course quiz questions (all modules must be completed; generated with AI when needed)")
    public ResponseEntity<Object> courseQuiz(@PathVariable("course_id") Long courseId) {
        User user = CurrentUser.get();
        Optional<Course> course = courses.findByIdAndIsActiveTrue(courseId);
        if (course.isEmpty()) {
            return ApiResponse.error(404, "Course not found.");
        }
        long totalModules = modules.countByCourseIdAndIsActiveTrue(courseId);
        long completed = moduleProgress.countCompletedInCourse(user.getId(), courseId);
        if (completed < totalModules) {
            return ApiResponse.error(403, "You must complete all modules before taking the course quiz.");
        }
        try {
            List<CourseQuizQuestion> selected = quizService.courseQuestions(user, course.get());
            return ApiResponse.ok("Course quiz questions retrieved successfully.",
                    selected.stream().map(mapper::courseQuestion).toList());
        } catch (CourseQuizService.GenerationFailed e) {
            return ApiResponse.error(500, e.getMessage());
        }
    }

    @GetMapping("/modules/{module_id}/quiz/")
    @Operation(summary = "10 unseen module quiz questions (generated with AI when needed)")
    public ResponseEntity<Object> moduleQuiz(@PathVariable("module_id") Long moduleId) {
        User user = CurrentUser.get();
        Optional<CourseModule> module = modules.findByIdAndIsActiveTrue(moduleId);
        if (module.isEmpty()) {
            return ApiResponse.error(404, "Module not found.");
        }
        try {
            List<ModuleQuizQuestion> selected = quizService.moduleQuestions(user, module.get());
            return ApiResponse.ok("Module quiz questions retrieved successfully.",
                    selected.stream().map(mapper::moduleQuestion).toList());
        } catch (CourseQuizService.GenerationFailed e) {
            return ApiResponse.error(500, e.getMessage());
        }
    }

    @PostMapping("/quiz/submit/")
    @Transactional
    @Operation(summary = "Submit answers; >= 50% passes (module -> completed, course -> completed + certificate)",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = SubmitBody.class))))
    public ResponseEntity<Object> submit(RequestData data) {
        User user = CurrentUser.get();
        Map<String, Object> errors = new LinkedHashMap<>();
        String quizType = data.getString("quiz_type");
        if (!data.has("quiz_type")) {
            errors.put("quiz_type", List.of("This field is required."));
        } else if (!"course".equals(quizType) && !"module".equals(quizType)) {
            errors.put("quiz_type", List.of("\"" + quizType + "\" is not a valid choice."));
        }
        Long courseId = optionalInt(data, "course_id", errors);
        Long moduleId = optionalInt(data, "module_id", errors);
        Object rawAnswers = data.get("answers");
        if (!data.has("answers")) {
            errors.put("answers", List.of("This field is required."));
        } else if (!(rawAnswers instanceof List<?>)) {
            errors.put("answers", List.of("Expected a list of items but got type \""
                    + (rawAnswers == null ? "NoneType" : "str") + "\"."));
        }
        if (errors.isEmpty()) {
            if ("course".equals(quizType) && (courseId == null || courseId == 0)) {
                errors.put("non_field_errors", List.of("course_id is required for course quiz"));
            } else if ("module".equals(quizType) && (moduleId == null || moduleId == 0)) {
                errors.put("non_field_errors", List.of("module_id is required for module quiz"));
            }
        }
        if (!errors.isEmpty()) {
            return ApiResponse.failure(400).message("Invalid data provided.").put("errors", errors).build();
        }
        List<?> answers = (List<?>) rawAnswers;

        Course course = null;
        CourseModule module = null;
        if ("course".equals(quizType)) {
            course = courses.findByIdAndIsActiveTrue(courseId).orElse(null);
        } else {
            module = modules.findByIdAndIsActiveTrue(moduleId).orElse(null);
        }
        if (course == null && module == null) {
            return ApiResponse.error(404, "Course or module not found.");
        }

        int correct = 0;
        for (Object item : answers) {
            if (!(item instanceof Map<?, ?> answer)) {
                continue;
            }
            Long questionId = asLong(answer.get("question_id"));
            Object selected = answer.get("selected_option_id");
            if (questionId == null) {
                continue;
            }
            Long correctOption = course != null
                    ? correctCourseOption(questionId, course.getId())
                    : correctModuleOption(questionId, module.getId());
            // Python compares with ==, so only a JSON number can match the option id.
            if (correctOption != null && selected instanceof Number n && n.doubleValue() == correctOption) {
                correct++;
            }
        }
        int total = answers.size();

        Optional<UserQuizAttempt> existing = course != null
                ? attempts.findFirstByUserIdAndQuizTypeAndCourseId(user.getId(), "course", course.getId())
                : attempts.findFirstByUserIdAndQuizTypeAndModuleId(user.getId(), "module", module.getId());
        UserQuizAttempt attempt = existing.orElseGet(UserQuizAttempt::new);
        attempt.setUser(user);
        attempt.setQuizType(quizType);
        attempt.setCourse(course);
        attempt.setModule(module);
        attempt.setScore(correct);
        attempt.setTotalQuestions(total);
        Double percentage = null;
        if (total > 0) {
            percentage = correct * 100.0 / total;
            attempt.setPercentage(BigDecimal.valueOf(percentage).setScale(2, RoundingMode.HALF_UP));
            attempt.setPassed(percentage >= 50.0);
        } else if (attempt.getPercentage() == null) {
            attempt.setPercentage(BigDecimal.ZERO.setScale(2));
            attempt.setPassed(false);
        }
        attempts.save(attempt);

        CourseCertificate certificate = null;
        boolean certificateCreated = false;
        if (attempt.isPassed()) {
            if (course != null) {
                Course c = course;
                UserCourseProgress progress = courseProgress.findByUserIdAndCourseId(user.getId(), c.getId())
                        .orElseGet(() -> newCourseProgress(user, c));
                progress.markCompleted();
                progress.setCanRestart(true);
                courseProgress.save(progress);
                Optional<CourseCertificate> cert = certificates.findByUserIdAndCourseId(user.getId(), c.getId());
                if (cert.isEmpty()) {
                    certificate = new CourseCertificate();
                    certificate.setUser(user);
                    certificate.setCourse(c);
                    certificates.save(certificate);
                    certificateCreated = true;
                }
            } else {
                CourseModule m = module;
                UserModuleProgress progress = moduleProgress.findFirstByUserIdAndModuleId(user.getId(), m.getId())
                        .orElseGet(() -> {
                            UserModuleProgress p = new UserModuleProgress();
                            p.setUser(user);
                            p.setModule(m);
                            return p;
                        });
                progress.markCompleted();
                moduleProgress.save(progress);
            }
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("score", correct);
        body.put("total_questions", total);
        body.put("percentage", percentage != null ? percentage : attempt.getPercentage().doubleValue());
        body.put("passed", attempt.isPassed());
        body.put("attempt_id", attempt.getId());
        body.put("certificate_created", course != null && certificateCreated);
        body.put("certificate_id", certificateCreated ? certificate.getId() : null);
        body.put("certificate_number", certificateCreated ? certificate.getCertificateNumber() : null);
        return ApiResponse.ok("Quiz submitted successfully.", body);
    }

    private Long correctCourseOption(Long questionId, Long courseId) {
        return courseQuestions.findById(questionId)
                .filter(q -> q.isActive() && q.getCourse().getId().equals(courseId))
                .flatMap(q -> q.getOptions().stream().filter(CourseQuizOption::isCorrect).findFirst())
                .map(CourseQuizOption::getId).orElse(null);
    }

    private Long correctModuleOption(Long questionId, Long moduleId) {
        return moduleQuestions.findById(questionId)
                .filter(q -> q.isActive() && q.getModule().getId().equals(moduleId))
                .flatMap(q -> q.getOptions().stream().filter(ModuleQuizOption::isCorrect).findFirst())
                .map(ModuleQuizOption::getId).orElse(null);
    }

    private static Long optionalInt(RequestData data, String key, Map<String, Object> errors) {
        if (!data.has(key) || data.get(key) == null) {
            return null;
        }
        Object v = data.get(key);
        if (v instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            errors.put(key, List.of("A valid integer is required."));
            return null;
        }
    }

    private static Long asLong(Object v) {
        if (v instanceof Number n) {
            return n.longValue();
        }
        if (v instanceof String s) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static UserCourseProgress newCourseProgress(User user, Course course) {
        UserCourseProgress p = new UserCourseProgress();
        p.setUser(user);
        p.setCourse(course);
        return p;
    }

    // ------------------------------------------------------------ progress

    @GetMapping("/courses/{course_id}/progress/")
    @Transactional
    @Operation(summary = "Course progress with module completion, quiz scores and certificate")
    public ResponseEntity<Object> progress(@PathVariable("course_id") Long courseId) {
        User user = CurrentUser.get();
        Optional<Course> found = courses.findByIdAndIsActiveTrue(courseId);
        if (found.isEmpty()) {
            return ApiResponse.error(404, "Course not found.");
        }
        Course course = found.get();
        UserCourseProgress progress = courseProgress.findByUserIdAndCourseId(user.getId(), courseId)
                .orElseGet(() -> courseProgress.save(newCourseProgress(user, course)));
        UserQuizAttempt courseAttempt = attempts
                .findFirstByUserIdAndQuizTypeAndCourseId(user.getId(), "course", courseId).orElse(null);
        CourseCertificate certificate = null;
        if (progress.isCompleted() && courseAttempt != null && courseAttempt.isPassed()) {
            certificate = certificates.findByUserIdAndCourseIdAndIsActiveTrue(user.getId(), courseId).orElse(null);
        }

        List<CourseModule> active = modules.findActiveByCourse(courseId);
        List<Map<String, Object>> modulesData = new ArrayList<>();
        int completedCount = 0;
        for (CourseModule m : active) {
            UserModuleProgress mp = moduleProgress.findFirstByUserIdAndModuleId(user.getId(), m.getId()).orElse(null);
            UserQuizAttempt ma = attempts.findFirstByUserIdAndQuizTypeAndModuleId(user.getId(), "module", m.getId())
                    .orElse(null);
            boolean done = mp != null && mp.isCompleted();
            if (done) {
                completedCount++;
            }
            Map<String, Object> md = new LinkedHashMap<>();
            md.put("id", m.getId());
            md.put("title", m.getTitle());
            md.put("description", m.getDescription());
            md.put("image", mapper.relativeImage(m.getImage()));
            md.put("order", m.getOrder());
            md.put("is_completed", done);
            md.put("completed_at", mp != null ? Json.dt(mp.getCompletedAt()) : null);
            md.put("quiz_score", mapper.quizScore(ma));
            modulesData.add(md);
        }

        Map<String, Object> courseData = new LinkedHashMap<>();
        courseData.put("id", course.getId());
        courseData.put("title", course.getTitle());
        courseData.put("description", course.getDescription());
        courseData.put("image", mapper.relativeImage(course.getImage()));
        courseData.put("is_completed", progress.isCompleted());
        courseData.put("completed_at", Json.dt(progress.getCompletedAt()));
        courseData.put("can_restart", progress.isCanRestart());
        courseData.put("quiz_score", mapper.quizScore(courseAttempt));
        if (certificate != null) {
            Map<String, Object> cert = new LinkedHashMap<>();
            cert.put("id", certificate.getId());
            cert.put("certificate_number", certificate.getCertificateNumber());
            cert.put("issued_at", Json.dt(certificate.getIssuedAt()));
            courseData.put("certificate", cert);
        } else {
            courseData.put("certificate", null);
        }

        int total = active.size();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total_modules", total);
        summary.put("completed_modules", completedCount);
        summary.put("course_quiz_available", completedCount == total);
        summary.put("course_quiz_completed", courseAttempt != null && courseAttempt.isPassed());
        summary.put("overall_completion_percentage", total > 0
                ? BigDecimal.valueOf(completedCount * 100.0 / total).setScale(2, RoundingMode.HALF_EVEN).doubleValue()
                : 0);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("course", courseData);
        data.put("modules", modulesData);
        data.put("progress_summary", summary);
        return ApiResponse.ok("Course progress retrieved successfully.", data);
    }

    @GetMapping("/quiz/history/")
    @Operation(summary = "The user's latest attempt for every quiz")
    public ResponseEntity<Object> history() {
        User user = CurrentUser.get();
        return ApiResponse.ok("Quiz history retrieved successfully.",
                attempts.findByUserIdOrderByCreatedAtDesc(user.getId()).stream().map(mapper::attempt).toList());
    }

    @PostMapping("/courses/{course_id}/restart/")
    @Transactional
    @Operation(summary = "Restart a completed course (clears progress, attempts and question history)")
    public ResponseEntity<Object> restart(@PathVariable("course_id") Long courseId) {
        User user = CurrentUser.get();
        if (courses.findByIdAndIsActiveTrue(courseId).isEmpty()) {
            return ApiResponse.error(404, "Course not found.");
        }
        Optional<UserCourseProgress> found = courseProgress.findByUserIdAndCourseId(user.getId(), courseId);
        if (found.isEmpty()) {
            return ApiResponse.error(404, "Course progress not found.");
        }
        UserCourseProgress progress = found.get();
        if (!progress.isCanRestart()) {
            return ApiResponse.error(403, "Course cannot be restarted yet.");
        }
        progress.setCompleted(false);
        progress.setCompletedAt(null);
        progress.setCanRestart(false);
        courseProgress.save(progress);
        moduleProgress.resetForCourse(user.getId(), courseId);
        attempts.deleteByUserAndCourse(user.getId(), courseId);
        history.deleteCourseHistory(user.getId(), courseId);
        history.deleteModuleHistoryForCourse(user.getId(), courseId);
        return ApiResponse.ok("Course restarted successfully.");
    }

    @GetMapping("/course-status/")
    @Operation(summary = "Running and completed courses of the user")
    public ResponseEntity<Object> status() {
        User user = CurrentUser.get();
        List<Map<String, Object>> running = new ArrayList<>();
        List<Map<String, Object>> completed = new ArrayList<>();
        for (UserCourseProgress p : courseProgress.findByUserId(user.getId())) {
            Course c = p.getCourse();
            String status = attempts.findFirstByUserIdAndQuizTypeAndCourseId(user.getId(), "course", c.getId())
                    .map(a -> a.isPassed() ? "passed" : "failed").orElse("not_attempted");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("title", c.getTitle());
            m.put("description", c.getDescription());
            m.put("image", mapper.absoluteImage(c.getImage()));
            m.put("status", status);
            (p.isCompleted() ? completed : running).add(m);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("running_courses", running);
        data.put("completed_courses", completed);
        return ApiResponse.ok("Course status retrieved successfully.", data);
    }

    // ------------------------------------------------------------ certificates

    @GetMapping("/certificates/")
    @Operation(summary = "The user's certificates (?search, ?page, ?page_size)")
    public ResponseEntity<Object> certificates(HttpServletRequest request) {
        User user = CurrentUser.get();
        Specification<CourseCertificate> mine = (r, q, cb) -> cb.and(
                cb.equal(r.get("user").get("id"), user.getId()), cb.isTrue(r.get("isActive")));
        return Crud.wrappedPage(certificates, mine.and(Specs.search(request, "course.title", "certificateNumber")),
                Sort.by(Sort.Direction.DESC, "issuedAt"), request, mapper::certificate,
                "Certificates retrieved successfully.");
    }

    @GetMapping(value = "/certificates/{certificate_id}/pdf/")
    @Operation(summary = "Download a certificate as PDF")
    public ResponseEntity<?> certificatePdf(@PathVariable("certificate_id") Long certificateId) {
        User user = CurrentUser.get();
        Optional<CourseCertificate> cert = certificates.findByIdAndUserIdAndIsActiveTrue(certificateId, user.getId());
        if (cert.isEmpty()) {
            return ApiResponse.error(404, "Certificate not found.");
        }
        try {
            byte[] bytes = pdf.render(cert.get());
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"certificate_" + cert.get().getCertificateNumber() + ".pdf\"")
                    .body(bytes);
        } catch (Exception e) {
            return ApiResponse.error(500, "Error generating certificate: " + e.getMessage());
        }
    }
}
