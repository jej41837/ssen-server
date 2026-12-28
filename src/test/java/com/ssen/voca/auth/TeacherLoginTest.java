package com.ssen.voca.auth;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

// 서버 설정으로 등록한 교사가 관리자 로그인(이름·번호·관리자 공통 비밀번호)으로만 교사 권한을 얻는지 검증한다.
// 테스트마다 새 학교를 쓰므로 일반 로그인 제한 키가 겹치지 않는다. 관리자 비밀번호는 local 프로필 기본값이다.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TeacherLoginTest {

	private static final String PIN = "2468";
	private static final String ADMIN_PASSWORD = "local-admin-pass";
	private static final String ADMIN_FAILURE = "이름, 휴대폰 번호 또는 관리자 비밀번호가 올바르지 않아요.";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private TeacherAccountSeeder seeder;

	private String school;
	private String name;

	@BeforeEach
	void registerTeacher() {
		school = "교사학원-" + UUID.randomUUID();
		// 관리자 로그인은 이름으로 찾고 제한 키도 이름이라, 테스트마다 이름을 새로 만든다.
		name = "김선생" + UUID.randomUUID().toString().substring(0, 8);
		seeder.seed(List.of(new TeacherAccounts.Entry(school, "김선생", PIN), new TeacherAccounts.Entry(school, name, PIN)));
	}

	private ResultActions admin(String name, String pin, String password) throws Exception {
		return mockMvc.perform(post("/api/auth/admin-login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("name", name, "phoneLast4", pin, "adminPassword", password))));
	}

	private ResultActions auth(String path, String school, String name, String pin) throws Exception {
		return mockMvc.perform(post(path)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("school", school, "name", name, "phoneLast4", pin))));
	}

	private String accessToken(ResultActions result) throws Exception {
		return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("accessToken").asText();
	}

	private ResultActions listClassrooms(String token) throws Exception {
		return mockMvc.perform(get("/api/teacher/classrooms").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	@Test
	void teacherCannotGetATokenFromTheStudentLogin() throws Exception {
		auth("/api/auth/login", school, "김선생", PIN)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.message").value("선생님·조교는 관리자 로그인으로 들어와 주세요."))
				.andExpect(jsonPath("$.accessToken").doesNotExist());
	}

	@Test
	void registeredTeacherLogsInWithTheAdminLoginAndGetsTeacherRights() throws Exception {
		String token = accessToken(admin(name, PIN, ADMIN_PASSWORD).andExpect(status().isOk()));

		listClassrooms(token).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
		mockMvc.perform(post("/api/teacher/classrooms")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"교사 수업\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("교사 수업"));
		listClassrooms(token).andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void adminLoginAcceptsDifferentSpellingOfTheName() throws Exception {
		admin(" " + name.toUpperCase() + " ", PIN, ADMIN_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void adminLoginRejectsAWrongPinWrongPasswordOrUnknownNameWithTheSameMessage() throws Exception {
		admin(name, "0000", ADMIN_PASSWORD).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value(ADMIN_FAILURE));
		admin(name, PIN, "wrong-password").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value(ADMIN_FAILURE));
		admin(name + "없음", PIN, ADMIN_PASSWORD).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value(ADMIN_FAILURE));
	}

	@Test
	void adminLoginRequiresEveryField() throws Exception {
		admin(name, PIN, "").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("관리자 비밀번호를 입력해 주세요"));
		admin(name, "12", ADMIN_PASSWORD).andExpect(status().isBadRequest());
	}

	@Test
	void aStudentCannotUseTheAdminLoginEvenWithTheAdminPassword() throws Exception {
		String student = "관리학생" + UUID.randomUUID().toString().substring(0, 8);
		auth("/api/auth/signup", school, student, "1357").andExpect(status().isCreated());

		admin(student, "1357", ADMIN_PASSWORD).andExpect(status().isUnauthorized());
	}

	@Test
	void fiveWrongAdminPasswordsLockTheAdminLoginForThatName() throws Exception {
		for (int i = 0; i < 5; i++) {
			admin(name, PIN, "wrong-password-" + i).andExpect(status().isUnauthorized());
		}

		admin(name, PIN, ADMIN_PASSWORD).andExpect(status().isTooManyRequests());
	}

	@Test
	void meShowsTheTeacherRoleAndSchool() throws Exception {
		String token = accessToken(admin(name, PIN, ADMIN_PASSWORD));

		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("TEACHER"))
				.andExpect(jsonPath("$.name").value(name))
				.andExpect(jsonPath("$.school").value(school))
				.andExpect(jsonPath("$.email").value(nullValue()))
				.andExpect(jsonPath("$.classroom").value(nullValue()));
	}

	@Test
	void wrongPinIsUnauthorized() throws Exception {
		auth("/api/auth/login", school, "김선생", "0000")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("학교, 이름 또는 휴대폰 번호가 올바르지 않아요."));
	}

	@Test
	void unknownTeacherLikeLoginIsUnauthorized() throws Exception {
		auth("/api/auth/login", school, "박선생", PIN).andExpect(status().isUnauthorized());
		auth("/api/auth/login", school + "-다른학교", "김선생", PIN).andExpect(status().isUnauthorized());
	}

	@Test
	void studentTokenIsForbiddenOnTheTeacherApi() throws Exception {
		String token = accessToken(auth("/api/auth/signup", school, "이학생", "1357").andExpect(status().isCreated()));

		listClassrooms(token).andExpect(status().isForbidden());
	}

	@Test
	void studentSigningUpWithTheTeachersSchoolAndNameButAnotherPinStaysAStudent() throws Exception {
		String token = accessToken(auth("/api/auth/signup", school, "김선생", "1357").andExpect(status().isCreated()));

		listClassrooms(token).andExpect(status().isForbidden());
		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(jsonPath("$.role").value("STUDENT"));
		// 같은 (학교, 이름)이어도 각자 자기 번호로 로그인하면 각자의 계정이다.
		String student = accessToken(auth("/api/auth/login", school, "김선생", "1357").andExpect(status().isOk()));
		listClassrooms(student).andExpect(status().isForbidden());
		auth("/api/auth/login", school, "김선생", PIN).andExpect(status().isForbidden());
	}

	@Test
	void signingUpWithTheTeachersPinIsAConflictAndGivesNoToken() throws Exception {
		auth("/api/auth/signup", school, "김선생", PIN)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.accessToken").doesNotExist());
	}

	@Test
	void registeringATeacherWhoseSchoolNamePinMatchAnExistingStudentIsRefused() throws Exception {
		// 그대로 두면 그 학생이 교사 권한으로 로그인하게 되므로 등록 단계에서 막는다.
		String other = "겹침학원-" + UUID.randomUUID();
		auth("/api/auth/signup", other, "박선생", PIN).andExpect(status().isCreated());

		org.assertj.core.api.Assertions.assertThatThrownBy(
				() -> seeder.seed(List.of(new TeacherAccounts.Entry(other, "박선생", PIN))))
				.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void noTokenIsStillUnauthorizedOnTheTeacherApi() throws Exception {
		mockMvc.perform(get("/api/teacher/classrooms")).andExpect(status().isUnauthorized());
	}

	@Test
	void theOldEmailTeacherEndpointsAreGone() throws Exception {
		mockMvc.perform(post("/api/teacher/login").contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"a@b.com\",\"password\":\"password1\"}"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/teacher/signup").contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"x\",\"email\":\"a@b.com\",\"password\":\"password1\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void fiveWrongPinsLockTheTeacherOutAndSquatSignupsShareTheBucket() throws Exception {
		for (int i = 0; i < 4; i++) {
			auth("/api/auth/login", school, "김선생", "000" + i).andExpect(status().isUnauthorized());
		}
		// 가입 시도도 같은 (학교, 이름) 버킷의 5번째 시도로 센다.
		auth("/api/auth/signup", school, "김선생", "1357").andExpect(status().isCreated());

		auth("/api/auth/login", school, "김선생", PIN).andExpect(status().isTooManyRequests());
	}
}
