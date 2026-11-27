package com.yaz.youthconnect.dialaservice;

import java.util.List;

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

import tools.jackson.databind.ObjectMapper;

/** Dial-a-service categories and user requests (module "dial_a_service"). */
@RestController
@RequestMapping("/api/v1/admin")
@AdminModule("dial_a_service")
@Tag(name = "Admin - Dial A Service")
public class AdminDialAServiceController {

    record ServiceBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
                       @Schema(example = "[\"Counselling\", \"HIV testing\"]") List<String> services,
                       Boolean is_active) {
    }

    record ToggleBody(Boolean is_active) {
    }

    private final ServiceCategoryRepository services;
    private final DialAServiceRepository requests;
    private final DialAServiceMapper mapper;
    private final Cascade cascade;
    private final ObjectMapper json;

    public AdminDialAServiceController(ServiceCategoryRepository services, DialAServiceRepository requests,
                                       DialAServiceMapper mapper, Cascade cascade, ObjectMapper json) {
        this.services = services;
        this.requests = requests;
        this.mapper = mapper;
        this.cascade = cascade;
        this.json = json;
    }

    @GetMapping("/services/")
    @Operation(summary = "List dial-a-service categories (?search, ?is_active, ?page, ?page_size)")
    public ResponseEntity<Object> list(HttpServletRequest request) {
        return Crud.page(services, Specs.<ServiceCategory>bool(request, "is_active", "isActive")
                .and(Specs.search(request, "name", "services")), Crud.NEWEST_FIRST, request, mapper::category);
    }

    @PostMapping("/services/")
    @Operation(summary = "Create a dial-a-service category", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = ServiceBody.class))))
    public ResponseEntity<Object> create(RequestData data) {
        ServiceCategory s = new ServiceCategory();
        apply(s, data, false);
        services.save(s);
        return ApiResponse.admin(201, "Dial A Service created successfully.", mapper.category(s));
    }

    @GetMapping("/services/{pk}/")
    @Operation(summary = "Retrieve a dial-a-service category")
    public ResponseEntity<Object> get(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Dial A Service retrieved successfully.",
                mapper.category(Crud.get(services, pk)));
    }

    @RequestMapping(value = "/services/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a dial-a-service category", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = ServiceBody.class))))
    public ResponseEntity<Object> update(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        ServiceCategory s = Crud.get(services, pk);
        apply(s, data, Crud.isPartial(request));
        services.save(s);
        return ApiResponse.admin(200, "Dial A Service updated successfully.", mapper.category(s));
    }

    @DeleteMapping("/services/{pk}/")
    @Operation(summary = "Delete a dial-a-service category and its requests")
    public ResponseEntity<Object> delete(@PathVariable Long pk) {
        Crud.get(services, pk);
        cascade.delete(pk,
                "delete from DialAService d where d.category.id = :id",
                "delete from ServiceCategory s where s.id = :id");
        return ApiResponse.admin(200, "Dial A Service deleted successfully.");
    }

    @RequestMapping(value = "/services/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggle(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(services, pk, data, "Dial A Service status updated successfully.");
    }

    private void apply(ServiceCategory s, RequestData data, boolean partial) {
        FieldErrors e = new FieldErrors();
        String name = e.string(data, "name", true, false, 255, partial);
        Object list = e.json(data, "services", null, json);
        Boolean active = e.bool(data, "is_active");
        e.throwIfAny();
        if (name != null) {
            s.setName(name);
        }
        if (list != null) {
            s.setServices(list);
        }
        if (active != null) {
            s.setActive(active);
        }
    }

    // ------------------------------------------------------------ requests

    @GetMapping("/dial-service-requests/")
    @Operation(summary = "List user requests (?category_id, ?is_active, ?search, ?page, ?page_size)")
    public ResponseEntity<Object> requests(HttpServletRequest request) {
        return Crud.wrappedPage(requests, Specs.<DialAService>bool(request, "is_active", "isActive")
                        .and(Specs.fk(request, "category_id", "category", services::existsById))
                        .and(Specs.search(request, "name", "phoneNumber", "service", "user.fullName", "user.email",
                                "province.name", "district.name")),
                Crud.NEWEST_FIRST, request, mapper::adminRequest, "DialAService requests retrieved successfully.");
    }

    @DeleteMapping("/dial-service-requests/{pk}/")
    @Operation(summary = "Delete a user request")
    public ResponseEntity<Object> deleteRequest(@PathVariable Long pk) {
        requests.delete(Crud.get(requests, pk));
        return ApiResponse.admin(200, "DialAService request deleted successfully.");
    }
}
