# 업데이트 사이트 빌드하기 (5.0.x)

`tools/build-site.java`는 eGovFrame 플러그인의 업데이트 사이트(p2 저장소)를 명령줄에서 빌드하고, 결과물을 zip 파일 하나로 묶어서 로컬 p2 저장소 폴더에 넣는다. 이 문서는 `5.0.x` 브랜치(버전 5.0.3)에서 사용하는 명령을 정리한 것이다.

## 하는 일

1. **빌드**: Eclipse RCP를 화면 없이 실행해서 `tools/build-site/build-site.xml`을 실행한다. workspace를 새로 고치고 빌드한 다음, `update/site.xml`에 있는 피처 11개를 소스에서 컴파일해서 `update` 폴더에 p2 저장소(`features/`, `plugins/`, `content.jar`, `artifacts.jar`)로 만든다. `update/site.xml` 편집기의 **Build All**과 같은 작업이다.
2. **압축**: `update` 폴더의 `artifacts.jar`, `content.jar`, `features/`, `plugins/`, `site.xml`을 `egovframe-plugins-vNN.zip`으로 묶어서 `05-egovframe-plugins` 폴더에 넣는다.
3. **정리**: `update` 폴더에서 `artifacts.jar`, `content.jar`, `features/`, `plugins/`를 삭제하고, `update/site.xml`을 빌드하기 전의 내용으로 되돌린다.

모두 끝나면 `update` 폴더에는 `site.xml`만 남고, `git status`에는 변경된 파일이 나타나지 않는다.

## 읽는 곳과 만드는 곳

zip 파일을 넣는 곳은 기준 폴더 `/Users/EGOV-DEV/v5.0` 아래의 `05-egovframe-plugins`이다.

| 저장소 | 빌드에 쓰는 Eclipse RCP | 만드는 파일 (`05-egovframe-plugins`) |
|---|---|---|
| 5.0 macOS 저장소<br>`/Users/EGOV-DEV/v5.0/04_RCP/eclipse-rcp-2025-12-for-macOS/egovframe-eclipse-plugins` | 2025-12 (4.38)<br>`../Eclipse-rcp-2025-12.app` | `eclipse-2025-12/5.0.3/egovframe-plugins-vNN.zip` |
| 5.0 Windows·Linux 저장소<br>`/Users/EGOV-DEV/v5.0/04_RCP/eclipse-rcp-2025-03-for-Windows-Linux/egovframe-eclipse-plugins` | 2025-03 (4.35)<br>`../Eclipse-rcp-2025-03.app` | `eclipse-2025-03/5.0.3/egovframe-plugins-vNN.zip` |

### zip 파일을 넣는 폴더의 규칙

- 폴더는 `/Users/EGOV-DEV/v5.0/05-egovframe-plugins/eclipse-<릴리스>/<버전>`이다.
- `<릴리스>`는 빌드에 쓰는 Eclipse RCP의 `.eclipseproduct`에 있는 버전으로 정한다. 4.38은 `2025-12`, 4.35는 `2025-03`이다.
- `<버전>`은 `update/site.xml`에 있는 피처 버전에서 읽는다. 지금은 `5.0.3`이다. 기준 폴더의 `v<major>.<minor>`도 이 버전에서 정한다.
- 파일 이름은 `egovframe-plugins-vNN.zip`이다. `NN`은 그 폴더에 있는 파일과 폴더의 이름에서 `-vNN` 번호가 가장 높은 것에 1을 더한 값이다. `egovframe-plugins-v02-설명.zip`처럼 번호 뒤에 글자가 붙은 이름도 번호로 센다. `v02`까지 있다면 `v03`을 만들고, 하나도 없으면 `v01`을 만든다.
- 어떤 파일을 만들지는 실행할 때 `Archive` 줄에 출력한다.

### 폴더가 없을 때

zip 파일을 넣을 폴더가 없으면, 빌드를 시작하기 전에 폴더를 만들지 묻는다.

```text
The directory for the zip file does not exist: <폴더>
Create it and put the zip file there? [y/N]
```

- `y`(또는 `yes`)라고 답하면 폴더를 만들고, 빌드한 뒤에 zip 파일을 그 폴더에 넣는다.
- 다른 답을 하거나 답을 입력할 수 없는 환경이면, 폴더를 만들지 않고 빌드도 하지 않는다.
- `--archive-dir`로 지정한 폴더가 없을 때에도 똑같이 묻는다.
- 다만 기본 폴더는 `/Users/EGOV-DEV/v5.0/05-egovframe-plugins` 폴더가 있을 때에만 만든다. 이 폴더까지 없으면 묻지 않고 멈춘다.
- 폴더를 새로 만든 뒤에 빌드가 실패하면, 만든 폴더를 다시 삭제한다.

2026-12-16 현재 `/Users/EGOV-DEV/v5.0`에는 `05-egovframe-plugins` 폴더가 없다. 그래서 `--archive-dir`나 `--no-archive` 없이 실행하면 빌드하기 전에 멈춘다. `/Users/EGOV-DEV/v5.0/05-egovframe-plugins` 폴더를 만들어 두면, 그 아래의 `eclipse-<릴리스>/5.0.3` 폴더는 물어본 뒤에 만든다. 이 폴더를 쓰지 않으려면 `--archive-dir`로 다른 폴더를 지정하거나 `--no-archive`를 지정한다.

### zip 파일의 내용

- 최상위에 `artifacts.jar`, `content.jar`, `features/`, `plugins/`, `site.xml`이 들어간다. 압축을 풀지 않고 그대로 p2 저장소로 쓸 수 있다.
- zip 파일에 들어가는 `site.xml`에는 피처 버전의 qualifier가 빌드 시각으로 적혀 있다(`5.0.3.yyyyMMddHHmm`). `update` 폴더의 `site.xml`은 `5.0.3.qualifier`로 되돌아간다.
- macOS가 덧붙이는 파일(`.DS_Store`, `._*`, `__MACOSX`)은 넣지 않는다.

## 준비

- JDK 11 이상이 필요하다. 저장소 최상위 폴더에서 실행한다.
- 플러그인 프로젝트 import와 Target 설정을 마친 Eclipse workspace가 있어야 한다. 위 표의 저장소는 저장소 폴더가 workspace이다. workspace가 다른 폴더라면 `--workspace`로 지정한다.
- 같은 workspace를 열어 둔 Eclipse를 먼저 종료한다. 하나의 workspace는 하나의 Eclipse만 사용할 수 있다.
- Eclipse에서 저장하지 않은 변경은 빌드에 포함되지 않는다.
- Eclipse RCP는 저장소 폴더 옆에 둔다(macOS는 `../*.app`). 다른 위치에 있다면 `--eclipse`로 지정한다.

## 명령 예시

### 저장소에서 빌드

기본 폴더를 쓰려면 `05-egovframe-plugins` 폴더가 있어야 한다. 이 폴더가 있으면 옵션 없이 실행한다. 저장소 폴더 옆에 있는 Eclipse RCP(`../*.app`)로 빌드하고, 그 Eclipse의 릴리스에 맞는 폴더에 zip 파일을 넣는다. `eclipse-<릴리스>/5.0.3` 폴더가 없으면 만들지 묻는다.

```bash
# 한 번만: 기본 폴더의 상위 폴더를 만든다.
mkdir /Users/EGOV-DEV/v5.0/05-egovframe-plugins
```

```bash
# 5.0 macOS 저장소 (Eclipse 2025-12)
# -> /Users/EGOV-DEV/v5.0/05-egovframe-plugins/eclipse-2025-12/5.0.3/egovframe-plugins-vNN.zip
java tools/build-site.java
```

```bash
# 5.0 Windows·Linux 저장소 (Eclipse 2025-03)
# -> /Users/EGOV-DEV/v5.0/05-egovframe-plugins/eclipse-2025-03/5.0.3/egovframe-plugins-vNN.zip
java tools/build-site.java
```

### 실행하지 않고 미리 보기

`--dry-run`을 붙이면 아무것도 실행하지 않고, 실행할 Eclipse 명령과 만들 zip 파일만 출력한다. 폴더가 없어도 묻지 않으며, 실행하면 묻게 된다는 것만 알려 준다.

```bash
java tools/build-site.java --dry-run
```

### zip 파일을 넣을 폴더를 직접 지정

기본 폴더가 아닌 다른 폴더에 zip 파일을 넣으려면 `--archive-dir`로 지정한다. 예를 들어 `03_Plugins` 아래의 폴더에 넣으려면 다음과 같이 실행한다. 폴더가 없으면 만들지 묻는다.

```bash
java tools/build-site.java \
  --archive-dir /Users/EGOV-DEV/v5.0/03_Plugins/egovframe-plugin/5.0.3/macOS
```

### zip 파일을 만들지 않고 `update` 폴더에 그대로 두기

`--no-archive`를 지정하면 압축과 정리를 하지 않는다. 결과물이 `update` 폴더에 남고, `update/site.xml`에는 빌드 시각이 적힌 버전이 남는다. **Build All**을 실행한 것과 같은 상태이다.

```bash
java tools/build-site.java --no-archive
```

### 다른 폴더에 시험 삼아 빌드

`update` 폴더와 `05-egovframe-plugins` 폴더를 건드리지 않고 빌드해 보려면, `site.xml`을 복사한 폴더를 `-Dsite.dir`로 지정하고 `--no-archive`를 함께 지정한다. `-Dsite.dir`은 절대 경로로 쓴다.

```bash
mkdir -p /tmp/site-test
cp update/site.xml /tmp/site-test/
java tools/build-site.java --no-archive -Dsite.dir=/tmp/site-test
```

### Eclipse RCP와 workspace를 직접 지정

Eclipse RCP가 저장소 폴더 옆에 없거나, workspace가 저장소 폴더가 아닐 때 사용한다.

```bash
java tools/build-site.java \
  --eclipse /Users/EGOV-DEV/v5.0/04_RCP/eclipse-rcp-2025-12-for-macOS/Eclipse-rcp-2025-12.app \
  --workspace /Users/EGOV-DEV/v5.0/04_RCP/eclipse-rcp-2025-12-for-macOS/egovframe-eclipse-plugins
```

이때 컴파일하는 소스는 workspace에 있는 프로젝트의 것이고, `update` 폴더와 `site.xml`은 명령을 실행한 저장소의 것이다.

## 옵션

| 옵션 | 설명 | 기본값 |
|---|---|---|
| `--os` | 운영체제. `macos`, `windows`, `linux` 중 하나 | 실행 중인 운영체제 |
| `--eclipse` | Eclipse RCP의 실행 파일. macOS에서는 `.app` 폴더를 지정해도 된다. | 저장소 폴더 옆의 Eclipse RCP |
| `--workspace` | 플러그인 프로젝트가 있는 Eclipse workspace | 저장소 최상위 폴더 |
| `--buildfile` | Ant 빌드 파일 | `tools/build-site/build-site.xml` |
| `--archive-dir` | zip 파일을 넣을 폴더. 없는 폴더이면 만들지 묻는다. | `/Users/EGOV-DEV/v5.0/05-egovframe-plugins/eclipse-<릴리스>/5.0.3` |
| `--no-archive` | zip 파일을 만들지 않고, 결과물을 `update` 폴더에 그대로 둔다. | |
| `--dry-run` | 실행하지 않고 할 일만 출력한다. | |
| `-h`, `--help` | 도움말을 출력한다. | |

옵션이 아닌 인자는 Ant에 그대로 전달한다.

| Ant 인자 | 설명 |
|---|---|
| `clean` | `update` 폴더에 있는 이전 결과물을 지운다. |
| `build` | 빌드한다. 타깃을 지정하지 않으면 `clean build`를 실행한다. |
| `-Dsite.dir=<폴더>` | `update` 폴더 대신 사용할 폴더. `site.xml`이 들어 있어야 한다. 결과물을 만들고, zip 파일로 묶고, 정리하는 대상이 모두 이 폴더가 된다. |
| `-Dbuild.qualifier=<값>` | 빌드 시각 대신 사용할 qualifier |

## 참고

- 빌드가 실패하면 zip 파일을 만들지 않고 `update` 폴더도 정리하지 않는다. 컴파일 오류가 있으면 종료 코드 13으로 끝나고, 오류 메시지에 나오는 `logs.zip`에 마지막으로 실패한 피처의 로그가 들어 있다.
- zip 파일은 `egovframe-plugins-vNN.zip.part`라는 이름으로 쓰고, 다시 읽어서 확인한 다음에 이름을 바꾼다. 그래서 쓰다가 만 파일이 `-vNN.zip` 이름으로 남지 않는다. `update` 폴더는 그 뒤에 정리한다. zip 파일을 만들지 못하면 결과물은 `update` 폴더에 그대로 남는다.
- `build` 타깃을 실행하지 않을 때(예: `clean`만 지정)에는 zip 파일을 만들지 않는다.
- 빌드하기 전에 workspace를 새로 고치고 빌드하므로, 각 프로젝트의 `bin` 폴더가 다시 만들어진다.
- 옵션에 지정한 상대 경로는 현재 폴더를 기준으로 한다. 경로에 `*`가 있으면 작은따옴표로 감싸며, `*`는 하나의 항목과 일치해야 한다.
- macOS에서 Eclipse 2025-12로 빌드부터 압축과 정리까지 확인했다(2026-12-16). 이때 결과물과 zip 파일은 임시 폴더에 만들었다. Eclipse 2025-03으로는 빌드까지만 확인했다. Windows·Linux에서 실행하는 것은 확인하지 않았다.
