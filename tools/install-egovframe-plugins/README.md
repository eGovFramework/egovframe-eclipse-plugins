# 개발환경 패키지 만들기 (4.3.x)

`tools/install-egovframe-plugins.java`는 eGovFrame 플러그인을 설치한 개발환경(Eclipse) 압축 파일을 플랫폼별로 만든다. 이 문서는 `4.3.x` 브랜치(버전 4.3.2)에서 사용하는 명령을 정리한 것이다.

## 하는 일

1. **복사**: `01-eclipse`에 있는 Eclipse와 `workspace-egov`를 `06-egovframe-eclipse`의 새 `vNN` 폴더로 복사한다. `01-eclipse`는 읽기만 한다.
2. **설치**: 복사본에 p2 director로 `update/site.xml`의 피처 11개를 설치한다. 설치할 플러그인은 `05-egovframe-plugins`에 있는 업데이트 사이트 zip 파일에서 가져온다. *Help > Install New Software*로 설치한 것과 같은 결과가 된다.
3. **정리**: 복사본에서 Eclipse를 실행한 흔적(OSGi 캐시, 로그, 잠금 파일, 내장 브라우저 데이터)을 삭제한다.
4. **Recent workspaces 정리**: 복사한 Eclipse의 최근 workspace 목록(*General > Startup and Shutdown > Workspaces*)을 정리한다. Windows용은 한 항목으로 바꾸고, macOS·Linux용은 모두 지운다.
5. **perspective 설정**: 복사한 `workspace-egov`가 eGovFrame perspective로 열리도록 바꾼다.
6. **JRE 초기화**: 복사한 `workspace-egov`에 등록되어 있는 JRE 목록(*Java > Installed JREs*)을 지운다. 패키지를 받은 사람이 Eclipse를 처음 실행하면 그 컴퓨터에 맞게 다시 만들어진다.
7. **압축**: 복사본을 압축하고 복사본을 삭제한다. `vNN` 폴더에는 압축 파일만 남는다.

버전은 `egovframework.dev.imp.core/META-INF/MANIFEST.MF`의 `Bundle-Version`에서 읽는다. 버전이 4.3.2이므로 기준 폴더는 `/Users/EGOV-DEV/v4.3`이다.

## 읽는 곳과 만드는 곳

기준 폴더 `/Users/EGOV-DEV/v4.3` 아래의 경로이다. `01-eclipse`와 `05-egovframe-plugins`는 읽기만 한다.

| 플랫폼 인자 | Eclipse와 workspace (`01-eclipse`) | 업데이트 사이트 (`05-egovframe-plugins`) | 만드는 파일 (`06-egovframe-eclipse`) |
|---|---|---|---|
| `macos` | `macOS-AArch64/eGovFrameDev-4.3.2-macOS-AArch64.app`<br>`macOS-AArch64/workspace-egov` | `eclipse-2024-09/4.3.2/*-vNN.zip` | `macOS-AArch64/4.3.2/vNN/eGovFrameDev-4.3.2-macOS-AArch64.zip` |
| `linux` | `Linux-64bit/eGovFrameDev-4.3.2-Linux-64bit/eclipse`<br>`Linux-64bit/eGovFrameDev-4.3.2-Linux-64bit/workspace-egov` | `eclipse-2024-03/4.3.2/*-vNN.zip` | `Linux-64bit/4.3.2/vNN/eGovFrameDev-4.3.2-Linux-64bit.tar.gz` |
| `windows` | `Windows-64bit/eGovFrameDev-4.3.2-Windows-64bit/eclipse`<br>`Windows-64bit/eGovFrameDev-4.3.2-Windows-64bit/workspace-egov` | `eclipse-2024-03/4.3.2/*-vNN.zip` | `Windows-64bit/4.3.2/vNN/eGovFrameDev-4.3.2-Windows-64bit.zip` |

### 업데이트 사이트를 고르는 규칙

- 폴더는 `05-egovframe-plugins/eclipse-<릴리스>/<버전>`이다. `<릴리스>`는 패키지에 넣을 Eclipse의 `.eclipseproduct`에 있는 버전으로 정한다. 4.33은 `2024-09`, 4.31은 `2024-03`이다. `<버전>`은 플러그인 소스의 버전(4.3.2)이다.
- 그 폴더에 있는 zip 파일 중에서 이름의 `-vNN` 번호가 가장 높은 것을 사용한다. `egovframe-plugins-v02-설명.zip`처럼 번호 뒤에 글자가 붙은 파일도 번호로 센다. 압축을 풀어 둔 폴더는 보지 않는다.
- 가장 높은 번호의 zip 파일이 두 개 이상이면 멈춘다. 이때에는 `--repository`로 하나를 지정한다.
- 어떤 파일을 골랐는지는 실행할 때 `Repository` 줄에 출력한다.

### 패키지를 만드는 위치의 규칙

- 버전 폴더는 플랫폼 폴더에 있는 `4.3.N` 폴더 중에서 패치 버전이 가장 높은 것을 사용한다. 하나도 없으면 `4.3.2` 폴더를 만든다.
- `vNN`은 버전 폴더에 있는 가장 높은 번호에 1을 더한 새 폴더이다. `v02-설명`처럼 뒤에 글자가 붙은 폴더도 번호로 센다. `v02`까지 있다면 `v03`을 만든다.
- 압축 파일의 최상위에는 Eclipse(`eclipse` 폴더 또는 `.app`)와 `workspace-egov`가 들어간다.

## 준비

- JDK 11 이상과 `tar`, `zip` 명령이 필요하다. 저장소 최상위 폴더에서 실행한다.
- 플랫폼 인자는 만들 패키지의 플랫폼이다. 스크립트를 실행하는 운영체제와 달라도 된다. macOS에서 세 플랫폼을 모두 만들 수 있다.
- 설치할 업데이트 사이트의 zip 파일이 위 표의 `05-egovframe-plugins` 폴더에 있어야 한다. `java tools/build-site.java`로 빌드하면 그 폴더에 `egovframe-plugins-vNN.zip`이 만들어진다.
- `--eclipse`에는 설치를 실행할 Eclipse RCP를 지정한다. 스크립트를 실행하는 운영체제에서 실행되는 것이어야 하고, 패키지에 넣을 Eclipse와 버전이 같아야 한다.

| 플랫폼 인자 | Eclipse 버전 | `--eclipse` |
|---|---|---|
| `macos` | 2024-09 (4.33) | `/Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-09/eclipse-rcp-2024-09.app` |
| `linux`, `windows` | 2024-03 (4.31) | `/Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-03/eclipse-rcp-2024-03.app` |

## 명령 예시

### macOS-AArch64

```bash
java tools/install-egovframe-plugins.java macos \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-09/eclipse-rcp-2024-09.app
```

### Linux-64bit

```bash
java tools/install-egovframe-plugins.java linux \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-03/eclipse-rcp-2024-03.app
```

### Windows-64bit

```bash
java tools/install-egovframe-plugins.java windows \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-03/eclipse-rcp-2024-03.app
```

### 전용 저장소에서 실행

`--eclipse`를 생략하면 저장소 폴더 옆에 있는 Eclipse RCP(`../*.app`)를 사용한다. 그러므로 브랜치별 전용 저장소에서는 플랫폼만 지정하면 된다.

```bash
# 4.3 macOS 저장소 (Eclipse 2024-09)
java tools/install-egovframe-plugins.java macos

# 4.3 Windows·Linux 저장소 (Eclipse 2024-03)
java tools/install-egovframe-plugins.java linux
java tools/install-egovframe-plugins.java windows
```

### 실행하지 않고 미리 보기

명령 끝에 `--dry-run`을 붙이면 아무것도 만들지 않고, 읽는 곳과 고른 업데이트 사이트, 만들 파일, 실행할 명령만 출력한다.

```bash
java tools/install-egovframe-plugins.java windows \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-03/eclipse-rcp-2024-03.app \
  --dry-run
```

### 업데이트 사이트를 직접 지정

번호가 가장 높은 zip 파일이 아닌 다른 것을 설치하려면 `--repository`로 지정한다. zip 파일, 폴더, URL을 쓸 수 있다.

```bash
java tools/install-egovframe-plugins.java macos \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-09/eclipse-rcp-2024-09.app \
  --repository /Users/EGOV-DEV/v4.3/05-egovframe-plugins/eclipse-2024-09/4.3.2/egovframe-plugins-v01.zip
```

## 옵션

| 옵션 | 설명 | 기본값 |
|---|---|---|
| `--repository` | 설치할 p2 저장소. zip 파일, 폴더, URL | `05-egovframe-plugins/eclipse-<릴리스>/4.3.2`에서 `-vNN` 번호가 가장 높은 zip 파일 |
| `--eclipse` | 설치를 실행할 Eclipse RCP의 실행 파일. macOS에서는 `.app` 폴더를 지정해도 된다. | 저장소 폴더 옆의 Eclipse RCP |
| `--base` | `01-eclipse`, `05-egovframe-plugins`, `06-egovframe-eclipse`가 있는 기준 폴더 | `/Users/EGOV-DEV/v4.3` |
| `--profile` | Eclipse의 p2 프로파일 | Eclipse의 `configuration/config.ini`에 있는 `eclipse.p2.profile` |
| `--dry-run` | 실행하지 않고 할 일만 출력한다. | |
| `-h`, `--help` | 도움말을 출력한다. | |

## 참고

- 실행 도중에 실패하면 새로 만든 `vNN` 폴더를 삭제한다. 업데이트 사이트를 읽을 수 없으면 복사를 시작하기 전에 멈춘다.
- 정리 단계에서 삭제하는 것은 Eclipse의 `configuration/org.eclipse.osgi`, `configuration/org.eclipse.core.runtime`, `configuration/org.eclipse.epp.mpc.ui`, `configuration/*.log`와 workspace의 `.metadata/.lock`, `.metadata/.lock_info`, `.metadata/.log`, `.metadata/.plugins/org.eclipse.swt/EBWebView`이다. `EBWebView`는 Windows에서 Eclipse의 내장 브라우저(WebView2)가 방문 기록, 쿠키, 로그인 데이터를 저장하는 폴더이며, 내장 브라우저를 다시 사용하면 새로 만들어진다.
- Recent workspaces 정리 단계에서는 복사한 Eclipse의 `configuration/.settings/org.eclipse.ui.ide.prefs`에 있는 `RECENT_WORKSPACES` 값을 바꾼다. `01-eclipse`에 있는 원본에는 그 Eclipse를 준비한 컴퓨터의 workspace 경로가 들어 있다.

  | 플랫폼 | `RECENT_WORKSPACES` |
  |---|---|
  | `windows` | `C:\eGovFrameDev-4.3.2-Windows-64bit\workspace-egov` |
  | `macos`, `linux` | 빈 값(항목 없음) |

  - Windows용의 값은 압축 파일을 `C:\eGovFrameDev-4.3.2-Windows-64bit` 폴더에 풀었을 때의 `workspace-egov` 위치이다. Eclipse를 실행하면 workspace를 고르는 창에 이 경로가 먼저 나온다.
  - 같은 파일의 다른 설정(`MAX_RECENT_WORKSPACES`, `SHOW_WORKSPACE_SELECTION_DIALOG` 등)과 줄바꿈은 그대로 둔다. 파일이나 `RECENT_WORKSPACES` 줄이 없으면 macOS·Linux용에서는 아무것도 하지 않는다.
- perspective 설정 단계에서는 복사한 `workspace-egov`에서 두 가지를 바꾼다. `01-eclipse`에 있는 원본 workspace는 바꾸지 않는다.
  - `.metadata/.plugins/org.eclipse.e4.workbench/workbench.xmi`를 삭제한다. 이 파일에는 마지막으로 열려 있던 perspective(원본에서는 Java EE)와 창 크기, 뷰 배치가 저장되어 있다. 이 파일이 남아 있으면 Eclipse는 아래 설정을 읽지 않고 저장된 perspective로 연다.
  - `.metadata/.plugins/org.eclipse.core.runtime/.settings/org.eclipse.ui.prefs`에 `defaultPerspectiveId=egovframework.dev.imp.core.perspectives.egovperspective`를 넣는다. 파일에 있던 다른 설정(`showIntro=false` 등)과 줄바꿈은 그대로 둔다.
  - 패키지를 받은 사람이 Eclipse를 처음 실행하면 eGovFrame perspective의 기본 배치로 화면이 새로 만들어진다. 이 설정은 `workspace-egov`에만 적용되며, 새로 만드는 다른 workspace는 Eclipse의 기본 perspective(Java EE)로 열린다.
- JRE 초기화 단계에서는 복사한 `workspace-egov`에서 세 가지를 지운다. `01-eclipse`에 있는 원본 workspace에는 그 workspace를 준비한 컴퓨터의 JRE 경로가 들어 있으며, 원본은 바꾸지 않는다.

  | 위치 (`.metadata/.plugins` 아래) | 지우는 것 |
  |---|---|
  | `org.eclipse.core.runtime/.settings/org.eclipse.jdt.launching.prefs` | `PREF_VM_XML`: Installed JREs 목록과 기본 JRE |
  | `org.eclipse.jdt.launching` | 폴더 전체: 감지한 JRE 정보의 캐시 |
  | `org.eclipse.core.runtime/.settings/org.eclipse.jdt.core.prefs` | `JRE_LIB`, `JRE_SRC`, `JRE_SRCROOT`: 기본 JRE의 경로를 담은 클래스패스 변수 |

  - 같은 파일의 다른 설정(컴파일러 버전 등)과 줄바꿈은 그대로 둔다. 지울 것이 없으면 아무것도 하지 않는다.
  - 패키지를 받은 사람이 Eclipse를 처음 실행하면 Eclipse에 내장된 JRE가 기본 JRE로 등록되고, *Detect available JVM installations at startup*(기본값이 켜짐)이 그 컴퓨터의 JDK를 찾아 목록에 추가한다.
  - 설치된 JDK가 모두 나오지는 않는다. Windows용(Eclipse 2024-03)은 `JAVA_HOME`, `JDK_HOME` 환경 변수와 `~/.sdkman`에서만 찾는다. `C:\Program Files\Java` 등에 설치한 JDK는 환경 변수로 지정하지 않으면 목록에 나오지 않으므로 직접 추가해야 한다.
- Windows용 패키지에서는 p2가 다시 쓴 설정 파일(`eclipse.ini`, `artifacts.xml`, `config.ini`, `bundles.info`, `platform.xml`)의 줄바꿈을 CRLF로 맞춘다.
- Linux용 `tar.gz`에는 파일 소유자를 `root`로 기록하고, macOS가 덧붙이는 파일(`._*`, `.DS_Store`)은 넣지 않는다.
- macOS에서 세 플랫폼의 패키지를 만드는 것까지 확인했다(2026-12-16). `macos` 패키지는 압축을 풀어 실행해서 eGovFrame perspective로 열리는 것을 확인했고, `linux`와 `windows` 패키지는 압축 파일 안의 workspace에 위 두 가지가 반영된 것만 확인했다. 세 패키지의 `org.eclipse.ui.ide.prefs`는 손으로 만든 `v02` 패키지의 것과 같다. Linux·Windows용 패키지를 해당 운영체제에서 실행해 보는 것과, 스크립트를 Windows·Linux에서 실행하는 것은 확인하지 않았다.
- JRE 초기화 단계는 macOS에서 세 플랫폼의 패키지를 만들어 확인했다(2026-12-17). 세 패키지의 workspace에는 JRE 경로가 남아 있지 않다. `macos` 패키지는 압축을 풀어 실행해서, 내장된 JRE가 새 위치의 경로로 기본 JRE가 되고 그 컴퓨터의 JDK가 목록에 추가되는 것도 확인했다. `linux`와 `windows` 패키지의 JRE 감지는 해당 운영체제에서 확인하지 않았다.
