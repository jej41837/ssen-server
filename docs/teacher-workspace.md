# 선생님·조교 공용 관리자 API

`/api/teacher/workspace/classrooms`는 활성 교사 계정 전용입니다. 선생님과 조교 모두 `TEACHER` 권한을 사용하고 기존 `position` 표시는 유지합니다. 공용 관리자에서는 전체 클래스를 조회·수정하며 기존 소유자 전용 API의 권한은 그대로입니다.

| 경로 | 동작 |
| --- | --- |
| GET `/api/teacher/workspace/classrooms` | 전체 클래스 목록 |
| GET `/{id}/words` | 클래스 단어장 |
| PUT `/{id}/words` | `{baseWords, words}` 스냅샷 비교 후 단어장 반영 |
| GET `/{id}/students` | 학생 ID·이름·학교 명단 |
| PUT `/{id}/students/{studentId}/classroom` | `{classroomId}`로 다른 클래스에 이동 |
| DELETE `/{id}/students/{studentId}` | 계정을 보존하며 수업에서 제외 |

첫 행 이후 상대 경로는 `/api/teacher/workspace/classrooms` 기준입니다.

단어장은 클래스 행을 잠근 뒤 원본 스냅샷과 현재 내용을 비교합니다. 다르면 409로 거절하고, 입력 전체를 검증한 뒤 한 트랜잭션에서 반영합니다. 기존 편집기·업로더의 쓰기도 같은 클래스 잠금을 사용합니다. 기존 ID와 북마크를 보존하고 신규 단어는 서버 ID를 부여하며, 삭제한 단어의 북마크는 기존 FK 정책에 따라 삭제됩니다. 신규 단어의 등록 순서는 실제 생성 시각으로 보존합니다.

학생 이동·제외는 원래 클래스와 학생 권한을 조건으로 변경하므로, 이미 이동한 학생이나 교사 계정은 오래된 명단으로 변경할 수 없습니다. 학생 계정·개인 단어는 삭제하지 않습니다. 비활성 교사는 기존 인증 필터와 관리자 API 모두 차단합니다.

현재 develop 스키마(V12)에서 새 마이그레이션 없이 적용합니다. 앱 작업은 [ssen-app #72](https://github.com/ssen-voca/ssen-app/issues/72)입니다.

검증: `./gradlew test`로 전체 서버 테스트를 실행합니다. 관리자 권한, 비활성 계정 차단, 스냅샷 충돌, 북마크 보존, 학생 이동·제외와 기존 단어 관리 동작을 확인합니다.
