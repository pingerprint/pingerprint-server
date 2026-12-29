package org.sopt.pingerprint.global.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.sopt.pingerprint.global.common.code.GlobalErrorCode;
import org.sopt.pingerprint.global.common.code.GlobalSuccessCode;
import org.sopt.pingerprint.global.common.response.BaseResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@WebMvcTest({
  GlobalExceptionHandlerTest.TestController.class,
  GlobalExceptionHandlerTest.ValidatedController.class
})
@Import({
  GlobalExceptionHandlerTest.TestController.class,
  GlobalExceptionHandlerTest.ValidatedController.class,
  GlobalExceptionHandlerTest.ValidatedService.class
})
class GlobalExceptionHandlerTest {

  @Autowired private MockMvc mockMvc;

  @Test
  @DisplayName("성공 응답에 데이터가 있으면 함께 내려준다")
  void successWithData() throws Exception {
    mockMvc
        .perform(get("/test/success"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.code").value("GLB-S001"))
        .andExpect(jsonPath("$.data").value("value"));
  }

  @Test
  @DisplayName("데이터가 없으면 data 필드를 생략한다")
  void successWithoutData() throws Exception {
    mockMvc
        .perform(get("/test/success-empty"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").doesNotHaveJsonPath());
  }

  @Test
  @DisplayName("비즈니스 예외는 에러 코드의 상태로 응답하고 상세 내용은 노출하지 않는다")
  void baseException() throws Exception {
    mockMvc
        .perform(get("/test/business"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.code").value("GLB-E008"))
        .andExpect(jsonPath("$.message").value("이미 존재하는 리소스입니다."))
        .andExpect(jsonPath("$.data").doesNotHaveJsonPath())
        .andExpect(content().string(not(containsString("internal-detail"))));
  }

  @Test
  @DisplayName("요청 본문 검증에 실패하면 필드별 메시지를 400으로 응답한다")
  void invalidBody() throws Exception {
    mockMvc
        .perform(
            post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("GLB-E001"))
        .andExpect(jsonPath("$.data.name").value("이름은 필수입니다."));
  }

  @Test
  @DisplayName("객체 단위 검증에 실패하면 객체 이름과 메시지를 400으로 응답한다")
  void invalidObject() throws Exception {
    mockMvc
        .perform(
            post("/test/object")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"start\":2,\"end\":1}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("GLB-E001"))
        .andExpect(jsonPath("$.data.testRange").value("시작은 끝보다 클 수 없습니다."));
  }

  @Test
  @DisplayName("요청 파라미터 검증에 실패하면 파라미터별 메시지를 400으로 응답한다")
  void invalidParameter() throws Exception {
    mockMvc
        .perform(get("/test/param").param("page", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("GLB-E001"))
        .andExpect(jsonPath("$.data.page").value("1 이상이어야 합니다."));
  }

  @Test
  @DisplayName("객체로 받은 파라미터의 형식이 틀리면 내부 정보 없이 400으로 응답한다")
  void modelAttributeTypeMismatch() throws Exception {
    mockMvc
        .perform(get("/test/model").param("size", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.data.size").value("요청 값의 형식이 올바르지 않습니다."))
        .andExpect(content().string(not(containsString("java.lang"))));
  }

  @ParameterizedTest
  @CsvSource({
    "/test/param, page, 필수 요청 값입니다.",
    "/test/header, X-Test, 필수 요청 값입니다.",
    "/test/cookie, token, 필수 요청 값입니다.",
    "/test/path/%20, id, 필수 요청 값입니다.",
    "/test/param?page=abc, page, 요청 값의 형식이 올바르지 않습니다.",
    "/test/path/abc, id, 요청 값의 형식이 올바르지 않습니다."
  })
  @DisplayName("필수 값이 없거나 형식이 틀리면 어떤 값이 잘못됐는지 400으로 응답한다")
  void invalidRequest(String url, String field, String message) throws Exception {
    mockMvc
        .perform(get(URI.create(url)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("GLB-E001"))
        .andExpect(jsonPath("$.data['" + field + "']").value(message));
  }

  @ParameterizedTest
  @ValueSource(strings = {"{", "", "null", "[]", "{\"name\":}"})
  @DisplayName("JSON 문법이 틀리거나 본문 전체가 잘못되면 사유 없이 400으로 응답한다")
  void malformedJson(String body) throws Exception {
    mockMvc
        .perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("GLB-E001"))
        .andExpect(jsonPath("$.data").doesNotHaveJsonPath());
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "/test/object | {\"start\":\"secret\",\"end\":1} | start",
        "/test/object | {\"end\":1} | start",
        "/test/nested | {\"range\":{\"start\":1,\"end\":\"secret\"}} | range.end",
        "/test/nested | {\"ranges\":[{\"start\":1,\"end\":2},{\"start\":\"secret\",\"end\":2}]} | ranges[1].start",
        "/test/nested | {\"type\":\"secret\"} | type",
        "/test/ranges | [{\"start\":\"secret\",\"end\":1}] | [0].start"
      })
  @DisplayName("JSON 값의 타입이 틀리면 입력값이나 내부 정보 없이 필드 경로를 400으로 응답한다")
  void jsonTypeMismatch(String url, String body, String field) throws Exception {
    mockMvc
        .perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("GLB-E001"))
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data['" + field + "']").value("요청 값의 형식이 올바르지 않습니다."))
        .andExpect(content().string(not(containsString("secret"))))
        .andExpect(content().string(not(containsString("org.sopt"))));
  }

  @Test
  @DisplayName("없는 경로는 404로 응답한다")
  void notFound() throws Exception {
    mockMvc
        .perform(get("/test/unknown"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("GLB-E004"));
  }

  @Test
  @DisplayName("지원하지 않는 HTTP 메서드는 405로 응답한다")
  void methodNotAllowed() throws Exception {
    mockMvc
        .perform(post("/test/success"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(header().string("Allow", containsString("GET")))
        .andExpect(jsonPath("$.code").value("GLB-E006"));
  }

  @Test
  @DisplayName("지원하지 않는 Content-Type은 415로 응답한다")
  void unsupportedMediaType() throws Exception {
    mockMvc
        .perform(post("/test/body").contentType(MediaType.TEXT_PLAIN).content("text"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.code").value("GLB-E009"));
  }

  @Test
  @DisplayName("예상하지 못한 예외는 내부 정보 없이 500으로 응답한다")
  void unexpectedException() throws Exception {
    mockMvc
        .perform(get("/test/unexpected"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("GLB-E005"))
        .andExpect(content().string(not(containsString("internal-detail"))));
  }

  @Test
  @DisplayName("컨트롤러에 @Validated가 있어도 파라미터 검증 실패는 400으로 응답한다")
  void validatedControllerParameter() throws Exception {
    mockMvc
        .perform(get("/test/validated/param").param("page", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("GLB-E001"))
        .andExpect(jsonPath("$.data.page").value("1 이상이어야 합니다."));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/test/validated/service", "/test/validated/return"})
  @DisplayName("서비스나 반환값의 검증 실패는 클라이언트 오류가 아니라 500으로 응답한다")
  void serverSideConstraintViolation(String url) throws Exception {
    mockMvc
        .perform(get(url))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("GLB-E005"))
        .andExpect(content().string(not(containsString("internal-detail"))));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/test/alias", "/test/validated/alias"})
  @DisplayName("파라미터 검증 실패의 키는 자바 변수명이 아니라 요청에 쓰인 이름이다")
  void aliasedParameter(String url) throws Exception {
    mockMvc
        .perform(get(url).param("user_id", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.data.user_id").value("1 이상이어야 합니다."))
        .andExpect(jsonPath("$.data.userId").doesNotExist());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/test/list", "/test/validated/list"})
  @DisplayName("목록 본문의 검증에 실패하면 항목의 위치를 키에 포함한다")
  void invalidListItems(String url) throws Exception {
    mockMvc
        .perform(
            post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content("[{\"name\":\"\"},{\"name\":\"a\"},{\"name\":\"\"}]"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.data.length()").value(2))
        .andExpect(jsonPath("$.data['[0].name']").value("이름은 필수입니다."))
        .andExpect(jsonPath("$.data['[2].name']").value("이름은 필수입니다."));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/test/tags", "/test/validated/tags"})
  @DisplayName("목록 파라미터의 검증에 실패하면 이름과 위치를 키로 쓴다")
  void invalidListParameter(String url) throws Exception {
    mockMvc
        .perform(get(url).param("tag", "a", " "))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data['tag[1]']").value("태그는 필수입니다."));
  }

  @Test
  @DisplayName("필수 파일이 없으면 파트 이름과 함께 400으로 응답한다")
  void missingPart() throws Exception {
    mockMvc
        .perform(multipart("/test/file"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("GLB-E001"))
        .andExpect(jsonPath("$.data.file").value("필수 요청 값입니다."));
  }

  @Test
  @DisplayName("파일 업로드 API에 multipart가 아닌 요청을 보내면 400으로 응답한다")
  void notMultipart() throws Exception {
    mockMvc
        .perform(post("/test/file").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("GLB-E001"));
  }

  @ParameterizedTest
  @CsvSource({
    "/test/too-large, 413, GLB-E010",
    "/test/condition, 400, GLB-E001",
    "/test/response-status, 404, GLB-E004",
    "/test/annotated-status, 410, GLB-E001",
    "/test/server-status, 500, GLB-E005"
  })
  @DisplayName("예외에 지정된 상태가 4xx면 그대로, 5xx면 500으로 응답하고 내부 정보는 숨긴다")
  void exceptionStatus(String url, int status, String code) throws Exception {
    mockMvc
        .perform(get(url))
        .andExpect(status().is(status))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.code").value(code))
        .andExpect(content().string(not(containsString("internal-detail"))));
  }

  @ParameterizedTest
  @CsvSource({"/test/success, application/xml", "/test/csv, application/json"})
  @DisplayName("지원하지 않는 Accept는 공통 형식의 406으로 응답한다")
  void notAcceptable(String url, String accept) throws Exception {
    mockMvc
        .perform(get(url).accept(accept))
        .andExpect(status().isNotAcceptable())
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.code").value("GLB-E011"));
  }

  @RestController
  static class TestController {

    @PostMapping("/test/nested")
    BaseResponse<Void> nested(@RequestBody TestNested request) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @PostMapping("/test/ranges")
    BaseResponse<Void> ranges(@RequestBody List<TestRange> ranges) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/alias")
    BaseResponse<Void> alias(
        @RequestParam("user_id") @Min(value = 1, message = "1 이상이어야 합니다.") int userId) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @PostMapping("/test/list")
    BaseResponse<Void> list(@RequestBody List<@Valid TestRequest> requests) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/tags")
    BaseResponse<Void> tags(
        @RequestParam("tag") List<@NotBlank(message = "태그는 필수입니다.") String> tags) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @PostMapping("/test/file")
    BaseResponse<Void> file(@RequestPart("file") MultipartFile file) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/too-large")
    BaseResponse<Void> tooLarge() {
      throw new MaxUploadSizeExceededException(1);
    }

    @GetMapping(value = "/test/condition", params = "required")
    BaseResponse<Void> condition() {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/response-status")
    BaseResponse<Void> responseStatus() {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "internal-detail");
    }

    @GetMapping("/test/annotated-status")
    BaseResponse<Void> annotatedStatus() {
      throw new GoneException();
    }

    @GetMapping("/test/server-status")
    BaseResponse<Void> serverStatus() {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "internal-detail");
    }

    @GetMapping(value = "/test/csv", produces = "text/csv")
    String csv() {
      return "a,b";
    }

    @GetMapping("/test/success")
    BaseResponse<String> success() {
      return BaseResponse.success(GlobalSuccessCode.OK, "value");
    }

    @GetMapping("/test/success-empty")
    BaseResponse<Void> successEmpty() {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/business")
    BaseResponse<Void> business() {
      throw new BaseException(GlobalErrorCode.DUPLICATE_RESOURCE, "internal-detail");
    }

    @PostMapping("/test/body")
    BaseResponse<Void> body(@Valid @RequestBody TestRequest request) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @PostMapping("/test/object")
    BaseResponse<Void> object(@Valid @RequestBody TestRange range) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/param")
    BaseResponse<Void> param(@RequestParam @Min(value = 1, message = "1 이상이어야 합니다.") int page) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/model")
    BaseResponse<Void> model(@ModelAttribute TestCondition condition) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/header")
    BaseResponse<Void> header(@RequestHeader("X-Test") String header) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/cookie")
    BaseResponse<Void> cookie(@CookieValue("token") String token) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/path/{id}")
    BaseResponse<Void> path(@PathVariable Long id) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/unexpected")
    BaseResponse<Void> unexpected() {
      throw new IllegalStateException("internal-detail");
    }
  }

  @Validated
  @RestController
  static class ValidatedController {

    @Autowired private ValidatedService validatedService;

    @GetMapping("/test/validated/param")
    public BaseResponse<Void> param(
        @RequestParam @Min(value = 1, message = "1 이상이어야 합니다.") int page) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/validated/alias")
    public BaseResponse<Void> alias(
        @RequestParam("user_id") @Min(value = 1, message = "1 이상이어야 합니다.") int userId) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @PostMapping("/test/validated/list")
    public BaseResponse<Void> list(@RequestBody List<@Valid TestRequest> requests) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/validated/tags")
    public BaseResponse<Void> tags(
        @RequestParam("tag") List<@NotBlank(message = "태그는 필수입니다.") String> tags) {
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/validated/service")
    public BaseResponse<Void> service() {
      validatedService.save(0);
      return BaseResponse.success(GlobalSuccessCode.OK);
    }

    @GetMapping("/test/validated/return")
    public @NotNull(message = "internal-detail") BaseResponse<Void> returnValue() {
      return null;
    }
  }

  @Validated
  static class ValidatedService {

    public void save(@Min(value = 1, message = "internal-detail") int value) {}
  }

  @ResponseStatus(HttpStatus.GONE)
  static class GoneException extends RuntimeException {

    GoneException() {
      super("internal-detail");
    }
  }

  record TestRequest(@NotBlank(message = "이름은 필수입니다.") String name) {}

  record TestCondition(Integer size) {}

  enum TestType {
    A
  }

  record TestNested(TestRange range, List<TestRange> ranges, TestType type) {}

  @ValidRange
  record TestRange(int start, int end) {}

  @Target(ElementType.TYPE)
  @Retention(RetentionPolicy.RUNTIME)
  @Constraint(validatedBy = RangeValidator.class)
  @interface ValidRange {

    String message() default "시작은 끝보다 클 수 없습니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
  }

  static class RangeValidator implements ConstraintValidator<ValidRange, TestRange> {

    @Override
    public boolean isValid(TestRange range, ConstraintValidatorContext context) {
      return range.start() <= range.end();
    }
  }
}
