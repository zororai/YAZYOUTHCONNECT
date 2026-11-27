package com.yaz.youthconnect.courses;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.domain.Sort;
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

/** Courses and course modules (module "course_management"). */
@RestController
@RequestMapping("/api/v1/admin")
@AdminModule("course_management")
@Tag(name = "Admin - Courses")
public class AdminCourseController {

    static final Sort MODULE_ORDER = Sort.by(Sort.Order.asc("order"), Sort.Order.desc("createdAt"));

    /** Every child table of a course, deleted before the course itself. */
    static final String[] COURSE_CASCADE = {
            "delete from UserQuizQuestionHistory h where h.courseQuestion.id in "
                    + "(select q.id from CourseQuizQuestion q where q.course.id = :id)",
            "delete from UserQuizQuestionHistory h where h.moduleQuestion.id in "
                    + "(select q.id from ModuleQuizQuestion q where q.module.course.id = :id)",
            "delete from CourseQuizOption o where o.question.id in "
                    + "(select q.id from CourseQuizQuestion q where q.course.id = :id)",
            "delete from ModuleQuizOption o where o.question.id in "
                    + "(select q.id from ModuleQuizQuestion q where q.module.course.id = :id)",
            "delete from CourseQuizQuestion q where q.course.id = :id",
            "delete from ModuleQuizQuestion q where q.module.id in (select m.id from CourseModule m where m.course.id = :id)",
            "delete from UserQuizAttempt a where a.course.id = :id",
            "delete from UserQuizAttempt a where a.module.id in (select m.id from CourseModule m where m.course.id = :id)",
            "delete from UserModuleProgress p where p.module.id in (select m.id from CourseModule m where m.course.id = :id)",
            "delete from UserCourseProgress p where p.course.id = :id",
            "delete from CourseCertificate c where c.course.id = :id",
            "delete from CourseModule m where m.course.id = :id",
            "delete from Course c where c.id = :id"};

    static final String[] MODULE_CASCADE = {
            "delete from UserQuizQuestionHistory h where h.moduleQuestion.id in "
                    + "(select q.id from ModuleQuizQuestion q where q.module.id = :id)",
            "delete from ModuleQuizOption o where o.question.id in "
                    + "(select q.id from ModuleQuizQuestion q where q.module.id = :id)",
            "delete from ModuleQuizQuestion q where q.module.id = :id",
            "delete from UserQuizAttempt a where a.module.id = :id",
            "delete from UserModuleProgress p where p.module.id = :id",
            "delete from CourseModule m where m.id = :id"};

    record CourseBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title, String description,
                      @Schema(type = "string", format = "binary") String image, Boolean is_active) {
    }

    record ModuleBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title, String description,
                      @Schema(type = "string", format = "binary") String image,
                      @Schema(description = "Defaults to the next number in the course") Integer order,
                      Boolean is_active) {
    }

    record ToggleBody(Boolean is_active) {
    }

    private final CourseRepository courses;
    private final CourseModuleRepository modules;
    private final CourseMapper mapper;
    private final MediaStorage media;
    private final Cascade cascade;

    public AdminCourseController(CourseRepository courses, CourseModuleRepository modules, CourseMapper mapper,
                                 MediaStorage media, Cascade cascade) {
        this.courses = courses;
        this.modules = modules;
        this.mapper = mapper;
        this.media = media;
        this.cascade = cascade;
    }

    // ------------------------------------------------------------ courses

    @GetMapping("/courses/")
    @Operation(summary = "List courses (?search, ?is_active, ?start_date, ?end_date, ?page, ?page_size)")
    public ResponseEntity<Object> list(HttpServletRequest request) {
        return Crud.wrappedPage(courses, Specs.<Course>bool(request, "is_active", "isActive")
                        .and(Specs.search(request, "title", "description")).and(Specs.createdBetween(request)),
                Crud.NEWEST_FIRST, request, mapper::adminCourseRow, "Courses retrieved successfully.");
    }

    @PostMapping("/courses/")
    @Operation(summary = "Create a course", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = CourseBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = CourseBody.class))}))
    public ResponseEntity<Object> create(RequestData data) {
        Course c = new Course();
        applyCourse(c, data, false);
        courses.save(c);
        return ApiResponse.admin(201, "Course created successfully.", mapper.adminCourse(c));
    }

    @GetMapping("/courses/{pk}/")
    @Operation(summary = "Retrieve a course with its modules")
    public ResponseEntity<Object> get(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Course retrieved successfully.", mapper.adminCourse(Crud.get(courses, pk)));
    }

    @RequestMapping(value = "/courses/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a course", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = CourseBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = CourseBody.class))}))
    public ResponseEntity<Object> update(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        Course c = Crud.get(courses, pk);
        applyCourse(c, data, Crud.isPartial(request));
        courses.save(c);
        return ApiResponse.admin(200, "Course updated successfully.", mapper.adminCourse(c));
    }

    @DeleteMapping("/courses/{pk}/")
    @Operation(summary = "Delete a course with its modules, quizzes, progress and certificates")
    public ResponseEntity<Object> delete(@PathVariable Long pk) {
        Course c = Crud.get(courses, pk);
        String image = c.getImage();
        java.util.List<String> moduleImages = c.getModules().stream().map(CourseModule::getImage).toList();
        cascade.delete(pk, COURSE_CASCADE);
        media.delete(image);
        moduleImages.forEach(media::delete);
        return ApiResponse.admin(200, "Course deleted successfully.");
    }

    @RequestMapping(value = "/courses/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggle(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(courses, pk, data, "Course status updated successfully.");
    }

    private void applyCourse(Course c, RequestData data, boolean partial) {
        FieldErrors e = new FieldErrors();
        String title = e.string(data, "title", true, false, 255, partial);
        String description = e.string(data, "description", false, true, 0, partial);
        FieldErrors.ImageUpdate image = e.imageUpdate(data, "image");
        Boolean active = e.bool(data, "is_active");
        e.throwIfAny();
        if (title != null) {
            c.setTitle(title);
        }
        if (data.has("description")) {
            c.setDescription(description);
        }
        replaceImage(image, c.getImage(), c::setImage, "courses/");
        if (active != null) {
            c.setActive(active);
        }
    }

    private void replaceImage(FieldErrors.ImageUpdate update, String old, java.util.function.Consumer<String> setter,
                              String uploadTo) {
        if (!update.change()) {
            return;
        }
        String next = media.apply(update, old, uploadTo);
        setter.accept(next);
        if (old != null && !old.equals(next)) {
            media.delete(old); // pre_save signal: remove the replaced file
        }
    }

    // ------------------------------------------------------------ modules

    @GetMapping("/courses/{course_id}/modules/")
    @Operation(summary = "List modules of a course (?search, ?is_active, ?page, ?page_size)")
    public ResponseEntity<Object> listModules(@PathVariable("course_id") Long courseId, HttpServletRequest request) {
        if (!courses.existsById(courseId)) {
            return ApiResponse.error(404, "Course not found.");
        }
        Specification<CourseModule> spec = ((Specification<CourseModule>) (r, q, cb) ->
                cb.equal(r.get("course").get("id"), courseId))
                .and(Specs.bool(request, "is_active", "isActive"))
                .and(Specs.search(request, "title", "description"));
        return Crud.wrappedPage(modules, spec, MODULE_ORDER, request, mapper::adminModule,
                "Course modules retrieved successfully.");
    }

    @PostMapping("/courses/{course_id}/modules/")
    @Operation(summary = "Create a module in a course", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = ModuleBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = ModuleBody.class))}))
    public ResponseEntity<Object> createModule(@PathVariable("course_id") Long courseId, RequestData data) {
        Course course = courses.findById(courseId).orElse(null);
        if (course == null) {
            return ApiResponse.error(404, "Course not found.");
        }
        CourseModule m = new CourseModule();
        m.setCourse(course);
        Integer order = applyModule(m, data, false);
        m.setOrder(order != null ? order : modules.maxOrder(courseId) + 1);
        modules.save(m);
        return ApiResponse.admin(201, "Course module created successfully.", mapper.adminModule(m));
    }

    @GetMapping("/modules/{pk}/")
    @Operation(summary = "Retrieve a module")
    public ResponseEntity<Object> getModule(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Course module retrieved successfully.", mapper.adminModule(Crud.get(modules, pk)));
    }

    @RequestMapping(value = "/modules/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a module", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = ModuleBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = ModuleBody.class))}))
    public ResponseEntity<Object> updateModule(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        CourseModule m = Crud.get(modules, pk);
        Integer order = applyModule(m, data, Crud.isPartial(request));
        if (order != null) {
            m.setOrder(order);
        }
        modules.save(m);
        return ApiResponse.admin(200, "Course module updated successfully.", mapper.adminModule(m));
    }

    @DeleteMapping("/modules/{pk}/")
    @Operation(summary = "Delete a module with its quiz and progress")
    public ResponseEntity<Object> deleteModule(@PathVariable Long pk) {
        CourseModule m = Crud.get(modules, pk);
        String image = m.getImage();
        cascade.delete(pk, MODULE_CASCADE);
        media.delete(image);
        return ApiResponse.admin(200, "Course module deleted successfully.");
    }

    @RequestMapping(value = "/modules/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggleModule(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(modules, pk, data, "Course module status updated successfully.");
    }

    /** Applies the module fields and returns the requested order (null = not given). */
    private Integer applyModule(CourseModule m, RequestData data, boolean partial) {
        FieldErrors e = new FieldErrors();
        String title = e.string(data, "title", true, false, 255, partial);
        String description = e.string(data, "description", false, true, 0, partial);
        FieldErrors.ImageUpdate image = e.imageUpdate(data, "image");
        Integer order = e.integer(data, "order", false, partial);
        if (order != null && order < 0) {
            e.add("Ensure this value is greater than or equal to 0.");
        }
        Boolean active = e.bool(data, "is_active");
        e.throwIfAny();
        if (title != null) {
            m.setTitle(title);
        }
        if (data.has("description")) {
            m.setDescription(description);
        }
        replaceImage(image, m.getImage(), m::setImage, "course_modules/");
        if (active != null) {
            m.setActive(active);
        }
        return order;
    }
}
