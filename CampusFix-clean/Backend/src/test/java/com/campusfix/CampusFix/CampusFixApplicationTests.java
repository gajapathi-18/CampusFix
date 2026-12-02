package com.campusfix.CampusFix;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.UserRepository;

import jakarta.servlet.http.Cookie;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CampusFixApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void contextLoads() {
	}

	@Test
	void adminApiRejectsUnauthenticatedRequests() throws Exception {
		mockMvc.perform(get("/api/admin/complaints"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void actuatorHealthIsPublic() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk());
	}

	@Test
	@Transactional
	@Rollback
	void loginCreatesSessionAndRoleRestrictionsAreApplied() throws Exception {
		User user = new User();
		user.setName("CampusFix Test");
		user.setEmail("auth-test@example.test");
		user.setPassword(passwordEncoder.encode("test-password"));
		user.setRole(UserRole.STUDENT);
		userRepository.save(user);

		MvcResult csrfResult = mockMvc.perform(get("/api/users/csrf"))
				.andExpect(status().isOk())
				.andReturn();
		Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
		assert csrfCookie != null;

		MvcResult loginResult = mockMvc.perform(
						org.springframework.test.web.servlet.request.MockMvcRequestBuilders
								.post("/api/users/login")
								.cookie(csrfCookie)
								.header("X-XSRF-TOKEN", csrfCookie.getValue())
								.contentType("application/json")
								.content("""
										{"email":"auth-test@example.test","password":"test-password"}
										"""))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession session = (MockHttpSession)
				loginResult.getRequest().getSession(false);

		mockMvc.perform(get("/api/users/me").session(session))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/complaints").session(session))
				.andExpect(status().isForbidden());
	}

}
