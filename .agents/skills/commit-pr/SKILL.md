---
name: commit-pr
description: 변경 내용을 팀 규칙에 맞게 커밋하고 PR 제목과 본문을 작성한다. 커밋, push, PR 작성을 요청할 때 사용한다.
---

# 커밋과 PR 작성

시작하기 전에 `AGENTS.md`의 안전 규칙과 Git 규칙을 읽는다.
요청받은 단계까지만 한다. 커밋 요청에는 push가, push 요청에는 PR 생성이 포함되지 않는다.
커밋과 push를 함께 요청받았으면 두 단계의 내용을 한 번에 보여주고 승인도 한 번만 받는다.

## 커밋

1. `git status`, `git diff`, `git diff --staged`로 변경 내용을 확인한다.
   새 파일은 `git diff`에 나오지 않으므로 직접 열어 확인한다. 단, `.env`나 키 파일은 열지 말고 커밋에서 뺀다.
2. 다음 중 하나라도 해당하면 멈추고 알린다.
   - 비밀값이나 개인정보가 있다.
   - 이번 작업과 무관하거나 누가 바꿨는지 알 수 없는 변경이 있다.
   - 빌드 결과물, 로그, IDE 설정, 큰 파일이 있다.
   - 충돌 표시가 남아 있거나 merge, rebase가 진행 중이다.
3. `main`, `develop`에 있거나 브랜치가 없는 상태(detached HEAD)면 이슈 번호를 확인해 규칙에 맞는 브랜치를 먼저 만든다.
   이슈 번호는 브랜치 이름에서 찾고, 없으면 묻는다.
4. 전체 테스트를 실행한다. 문서나 템플릿만 바꿨으면 생략한다. 실패하면 커밋하지 않고 알린다. 환경 문제로 실행할 수 없으면 그 사실을 알리고 계속할지 묻는다.
5. Git 규칙에 맞게 메시지를 쓰고, 커밋할 파일과 메시지를 보여준 뒤 **승인을 받는다.**
6. 승인받은 파일만 경로를 지정해 `git add`한다. `git add .`, `git add -A`, `git commit -a`는 쓰지 않는다.
7. `git diff --staged`가 승인받은 내용과 같은지 확인하고 커밋한다. hook이 실패하면 우회하지 않고 원인을 알린다.
8. `git status`와 `git log --oneline -5`로 결과를 확인해 알려준다.

## push

사용자가 요청했을 때만 한다.

1. `git fetch --prune origin` 후 현재 브랜치, 원격 주소, 올라갈 커밋 목록을 보여주고 **승인을 받는다.**
   커밋 목록은 `git log "origin/<현재 브랜치>..HEAD" --oneline`으로 확인한다. 원격에 현재 브랜치가 없으면 `git log "origin/<PR 대상 브랜치>..HEAD" --oneline`을 쓴다.
2. `git push -u origin HEAD`를 실행한다.
3. 거절되면 강제로 올리거나 임의로 pull, rebase하지 않고 원인을 알린다.

## PR

1. `git fetch origin` 후 PR 대상 브랜치와 비교해 전체 변경을 확인한다. (`git log "origin/<PR 대상 브랜치>..HEAD"`, `git diff "origin/<PR 대상 브랜치>...HEAD"`)
2. `.github/PULL_REQUEST_TEMPLATE.md`를 채운다. 검증 내용은 실제로 확인한 항목만 체크한다.
3. 제목, 대상 브랜치, 본문 초안을 복사할 수 있게 출력한다. 기본은 여기까지다.
4. 사용자가 PR 생성까지 요청했으면 초안에 대해 **승인을 받는다.** 그 후 본문을 저장소 밖의 임시 UTF-8 파일에 저장하고 실행한다.

   ```bash
   gh pr create --base <대상 브랜치> --title "<제목>" --body-file "<임시 파일>"
   ```
