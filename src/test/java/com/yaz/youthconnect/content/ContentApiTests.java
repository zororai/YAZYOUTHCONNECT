package com.yaz.youthconnect.content;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;
import com.yaz.youthconnect.TestSupport;
import com.yaz.youthconnect.locations.District;
import com.yaz.youthconnect.locations.DistrictRepository;
import com.yaz.youthconnect.locations.Province;
import com.yaz.youthconnect.locations.ProvinceRepository;
import com.yaz.youthconnect.security.JwtService;
import com.yaz.youthconnect.staff.ModulePermission;
import com.yaz.youthconnect.staff.StaffMember;
import com.yaz.youthconnect.staff.StaffMemberRepository;
import com.yaz.youthconnect.users.User;
import com.yaz.youthconnect.users.UserRepository;

@SpringBootTest
@ActiveProfiles("test")
class ContentApiTests {

    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService jwt;
    @Autowired StaffMemberRepository staff;
    @Autowired ProvinceRepository provinces;
    @Autowired DistrictRepository districts;

    MockMvc mvc;
    String admin;
    String appUser;

    @BeforeEach
    void setUp() {
        mvc = TestSupport.mvc(context);
        admin = TestSupport.bearer(jwt, TestSupport.user(users, encoder, "root@yc.test", true, true));
        appUser = TestSupport.bearer(jwt, TestSupport.user(users, encoder, "app@yc.test", false, false));
    }

    @Test
    void knowledgeBaseCrudAndAppDetails() throws Exception {
        MockMultipartFile image = new MockMultipartFile("image", "health tips.png", "image/png", new byte[]{1, 2, 3});
        String created = mvc.perform(multipart("/api/v1/admin/knowledge-base/categories/").file(image)
                        .param("name", "Sexual Health").param("description", "SRH basics")
                        .header("Authorization", admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status_code").doesNotExist())
                .andExpect(jsonPath("$.message").value("Knowledge base category created successfully."))
                .andExpect(jsonPath("$.data.image", startsWith("http://localhost/media/knowledge_base_categories/health_tips")))
                .andExpect(jsonPath("$.data.topic_count").value(0))
                .andReturn().getResponse().getContentAsString();
        Integer categoryId = JsonPath.read(created, "$.data.id");

        String topic = mvc.perform(post("/api/v1/admin/knowledge-base/topics/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Condoms\",\"description\":\"How to\",\"category\":" + categoryId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.category").value(categoryId))
                .andReturn().getResponse().getContentAsString();
        Integer topicId = JsonPath.read(topic, "$.data.id");

        mvc.perform(post("/api/v1/admin/knowledge-base/topics/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\",\"category\":999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This field may not be blank. Invalid pk \"999\" - object does not exist."));

        mvc.perform(get("/api/v1/admin/knowledge-base/topics/" + categoryId + "/list/?search=cond")
                        .header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Paginated results"))
                .andExpect(jsonPath("$.data.total_items").value(1))
                .andExpect(jsonPath("$.data.records[0].title").value("Condoms"));

        mvc.perform(get("/api/v1/admin/knowledge-base/categories/").header("Authorization", admin))
                .andExpect(jsonPath("$.data.records[0].topic_count").value(1));

        mvc.perform(patch("/api/v1/admin/knowledge-base/topics/" + topicId + "/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Condom use\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Condom use"));

        // Likes from the app
        mvc.perform(post("/api/v1/knowledge-base/topics/likes/" + topicId + "/").header("Authorization", appUser))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Knowledge base topic liked successfully."));

        mvc.perform(get("/api/v1/details/").header("Authorization", appUser))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status_code").value(200))
                .andExpect(jsonPath("$.data.helpline_details.social_links_data").isArray())
                .andExpect(jsonPath("$.data.knowledge_base_categories[0].image", startsWith("/media/")))
                .andExpect(jsonPath("$.data.topics_data[0].is_liked").value(true))
                .andExpect(jsonPath("$.data.topics_data[0].total_likes").value(1));

        mvc.perform(post("/api/v1/knowledge-base/topics/likes/" + topicId + "/").header("Authorization", appUser))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Knowledge base topic unliked successfully."));

        mvc.perform(delete("/api/v1/admin/knowledge-base/categories/" + categoryId + "/").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Knowledge base category deleted successfully."));
        mvc.perform(get("/api/v1/admin/knowledge-base/topics/" + topicId + "/").header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Not found."));
    }

    @Test
    void quotesToggleAndBookmarks() throws Exception {
        String q = mvc.perform(post("/api/v1/admin/quotes/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Stay strong\",\"author\":\"Anon\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(q, "$.data.id");

        mvc.perform(post("/api/v1/quotes/bookmarks/" + id + "/").header("Authorization", appUser))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status_code").value(201));

        mvc.perform(put("/api/v1/admin/quotes/" + id + "/toggle-status/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"is_active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.is_active").value(false));

        mvc.perform(post("/api/v1/quotes/likes/" + id + "/").header("Authorization", appUser))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Quote not found."));
    }

    @Test
    void staffPermissionsAreEnforced() throws Exception {
        User staffUser = TestSupport.user(users, encoder, "staff@yc.test", false, true);
        StaffMember member = staff.findByUserId(staffUser.getId()).orElseGet(() -> {
            StaffMember m = new StaffMember();
            m.setUser(staffUser);
            m.setRoleTitle("Content");
            ModulePermission p = new ModulePermission();
            p.setStaffMember(m);
            p.setModuleName("word_management");
            p.setCanView(true);
            m.getPermissions().add(p);
            return staff.save(m);
        });
        String token = TestSupport.bearer(jwt, member.getUser());

        mvc.perform(get("/api/v1/admin/words/").header("Authorization", token))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/admin/words/").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action."));
        mvc.perform(get("/api/v1/admin/quotes/").header("Authorization", token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/words/").header("Authorization", appUser))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/words/"))
                .andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/v1/admin/upload-image/").header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    @Test
    void serviceLocatorMultipartWithJsonFields() throws Exception {
        Province p = provinces.findAll().stream().findFirst().orElseGet(() -> {
            Province np = new Province();
            np.setName("Harare");
            np.setCode("HRE");
            return provinces.save(np);
        });
        District d = new District();
        d.setName("Harare Central");
        d.setCode("HC" + System.nanoTime());
        d.setProvince(p);
        districts.save(d);

        String body = mvc.perform(multipart("/api/v1/admin/service-locators/").header("Authorization", admin)
                        .param("name", "City Clinic")
                        .param("province", String.valueOf(p.getId()))
                        .param("district", String.valueOf(d.getId()))
                        .param("latitude", "-17.8292")
                        .param("whatsapp_active", "true")
                        .param("services", "[\"HIV testing\",\"Counselling\"]")
                        .param("operating_hours", "[{\"day_of_week\":\"tuesday\",\"start_time\":\"08:00\",\"end_time\":\"17:00\"},"
                                + "{\"day_of_week\":\"monday\",\"start_time\":\"09:00\",\"end_time\":\"16:30:00\"}]"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.latitude").value("-17.82920000"))
                .andExpect(jsonPath("$.data.whatsapp_active").value(true))
                .andExpect(jsonPath("$.data.district_name").value("Harare Central"))
                .andExpect(jsonPath("$.data.service_locator_services", hasSize(2)))
                .andExpect(jsonPath("$.data.service_locator_operating_hours[0].day_of_week").value("monday"))
                .andExpect(jsonPath("$.data.service_locator_operating_hours[0].end_time").value("16:30"))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(body, "$.data.id");

        mvc.perform(get("/api/v1/admin/service-locators/?search=clinic").header("Authorization", admin))
                .andExpect(jsonPath("$.message").value("Service locators retrieved successfully."))
                .andExpect(jsonPath("$.data.message").value("Paginated results"))
                .andExpect(jsonPath("$.data.data.records[0].id").value(id));

        mvc.perform(get("/api/v1/admin/provinces-with-districts/").header("Authorization", admin))
                .andExpect(jsonPath("$.data[0].districts").isArray());

        mvc.perform(get("/api/v1/admin/users/download-csv/").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(content().string(startsWith("ID,Full Name,Email,Phone Number,Country Code,Created At\r\n")))
                .andExpect(content().string(endsWith("+00:00\r\n")));
    }
}
