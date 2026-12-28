package com.ssen.voca.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 관리자(선생님·조교) 로그인. 이름·번호는 사람마다, 관리자 비밀번호는 모두가 같은 서버 설정값이다. */
public record AdminLoginRequest(
		@NotBlank(message = "이름을 입력해 주세요")
		@Size(max = 50, message = "이름은 50자 이하로 입력해 주세요")
		String name,
		@NotNull(message = "휴대폰 번호 뒤 4자리를 숫자로 입력해 주세요")
		@Pattern(regexp = "\\d{4}", message = "휴대폰 번호 뒤 4자리를 숫자로 입력해 주세요")
		String phoneLast4,
		@NotBlank(message = "관리자 비밀번호를 입력해 주세요")
		@Size(max = 100, message = "관리자 비밀번호를 확인해 주세요")
		String adminPassword) {

	/** 비밀번호·번호가 로그에 남지 않게 한다. */
	@Override
	public String toString() {
		return "AdminLoginRequest[name=" + name + ", phoneLast4=****, adminPassword=****]";
	}
}
