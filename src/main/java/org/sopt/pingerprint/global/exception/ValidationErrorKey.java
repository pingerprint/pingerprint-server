package org.sopt.pingerprint.global.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ElementKind;
import jakarta.validation.Path;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.List;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.annotation.SynthesizingMethodParameter;
import org.springframework.util.ReflectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;

/** 검증 실패 응답의 키. 클라이언트가 보낸 이름과 목록 내 위치를 사용. (예: user_id, [0].name, tags[1]) */
final class ValidationErrorKey {

  private static final List<Class<? extends Annotation>> NAMED_ANNOTATIONS =
      List.of(
          RequestParam.class,
          PathVariable.class,
          RequestHeader.class,
          CookieValue.class,
          RequestPart.class);

  private ValidationErrorKey() {}

  static String of(ParameterValidationResult result, MessageSourceResolvable error) {
    String position = position(result.getContainerIndex(), result.getContainerKey());
    if (error instanceof FieldError fieldError) {
      return join(position, fieldError.getField());
    }
    return requestName(result.getMethodParameter()) + position;
  }

  /** 컨트롤러 메서드 파라미터의 검증 실패에만 사용. */
  static String of(ConstraintViolation<?> violation) {
    Iterator<Path.Node> nodes = violation.getPropertyPath().iterator();
    Path.MethodNode methodNode = nodes.next().as(Path.MethodNode.class);
    Path.ParameterNode parameterNode = nodes.next().as(Path.ParameterNode.class);

    String key = "";
    boolean hasField = false;
    while (nodes.hasNext()) {
      Path.Node node = nodes.next();
      key += position(node.getIndex(), node.getKey());
      if (node.getKind() == ElementKind.PROPERTY) {
        key = join(key, node.getName());
        hasField = true;
      }
    }
    return hasField ? key : requestName(violation, methodNode, parameterNode) + key;
  }

  static String of(MismatchedInputException e) {
    String key = "";
    for (JacksonException.Reference reference : e.getPath()) {
      key =
          reference.getPropertyName() == null
              ? key + position(reference.getIndex(), null)
              : join(key, reference.getPropertyName());
    }
    return key;
  }

  private static String requestName(
      ConstraintViolation<?> violation,
      Path.MethodNode methodNode,
      Path.ParameterNode parameterNode) {
    Method method =
        ReflectionUtils.findMethod(
            violation.getRootBeanClass(),
            methodNode.getName(),
            methodNode.getParameterTypes().toArray(Class<?>[]::new));
    if (method == null) {
      return parameterNode.getName();
    }
    String name =
        annotatedName(new SynthesizingMethodParameter(method, parameterNode.getParameterIndex()));
    return name == null ? parameterNode.getName() : name;
  }

  private static String requestName(MethodParameter parameter) {
    String name = annotatedName(parameter);
    return name == null ? parameter.getParameterName() : name;
  }

  private static String annotatedName(MethodParameter parameter) {
    for (Class<? extends Annotation> type : NAMED_ANNOTATIONS) {
      Annotation annotation = parameter.getParameterAnnotation(type);
      if (annotation != null
          && AnnotationUtils.getValue(annotation, "name") instanceof String name
          && StringUtils.hasText(name)) {
        return name;
      }
    }
    return null;
  }

  private static String position(Integer index, Object key) {
    if (index != null) {
      return "[" + index + "]";
    }
    return key == null ? "" : "[" + key + "]";
  }

  private static String join(String prefix, String field) {
    return prefix.isEmpty() ? field : prefix + "." + field;
  }
}
