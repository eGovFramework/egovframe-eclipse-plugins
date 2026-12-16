# 개발환경 패키지 만들기 (5.1.x)

`tools/install-egovframe-plugins.java`는 eGovFrame 플러그인을 설치한 개발환경(Eclipse) 압축 파일을 플랫폼별로 만든다. 이 문서는 `5.1.x` 브랜치(버전 5.1.0)에서 사용하는 명령을 정리한 것이다.

## 하는 일

1. **복사**: `01-eclipse`에 있는 Eclipse와 `workspace-egov`를 `06-egovframe-eclipse`의 새 `vNN` 폴더로 복사한다. `01-eclipse`는 읽기만 한다.
2. **설치**: 복사본에 p2 director로 `update/site.xml`의 피처 11개를 설치한다. *Help > Install New Software*로 설치한 것과 같은 결과가 된다.
3. **정리**: 복사본에서 Eclipse를 실행한 흔적(OSGi 캐시, 로그, 잠금 파일)을 삭제한다.
4. **압축**: 복사본을 압축하고 복사본을 삭제한다. `vNN` 폴더에는 압축 파일만 남는다.

버전은 `egovframework.dev.imp.core/META-INF/MANIFEST.MF`의 `Bundle-Version`에서 읽는다. 버전이 5.1.0이므로 기준 폴더는 `/Users/EGOV-DEV/v5.1`이다.

## 읽는 곳과 만드는 곳

기준 폴더 `/Users/EGOV-DEV/v5.1` 아래의 경로이다.

| 플랫폼 인자 | 읽는 곳 (`01-eclipse`) | 만드는 파일 (`06-egovframe-eclipse`) |
|---|---|---|
| `macos` | `macOS-AArch64/eGovFrameDev-5.1.0-macOS-AArch64.app`<br>`macOS-AArch64/workspace-egov` | `macOS-AArch64/5.1.0/vNN/eGovFrameDev-5.1.0-macOS-AArch64.zip` |
| `linux` | `Linux-64bit/eGovFrameDev-5.1.0-Linux-64bit/eclipse`<br>`Linux-64bit/eGovFrameDev-5.1.0-Linux-64bit/workspace-egov` | `Linux-64bit/5.1.0/vNN/eGovFrameDev-5.1.0-Linux-64bit.tar.gz` |
| `windows` | `Windows-64bit/eGovFrameDev-5.1.0-Windows-64bit/eclipse`<br>`Windows-64bit/eGovFrameDev-5.1.0-Windows-64bit/workspace-egov` | `Windows-64bit/5.1.0/vNN/eGovFrameDev-5.1.0-Windows-64bit.zip` |

- `macos`는 `macOS-AArch64` 패키지를 만든다. `macOS-x86_64` 패키지는 만들지 않는다.
- `linux`와 `windows`는 위 표의 "읽는 곳"에 Eclipse와 `workspace-egov`를 넣은 뒤에 실행할 수 있다. 2026-12-16 현재 `01-eclipse`에는 `Linux-64bit`와 `Windows-64bit` 폴더가 없으므로, 그 전에 실행하면 `Not found` 메시지를 출력하고 멈춘다.
- 버전 폴더는 플랫폼 폴더에 있는 `5.1.N` 폴더 중에서 패치 버전이 가장 높은 것을 사용한다. 하나도 없으면 `5.1.0` 폴더를 만든다. `5.1.0-beta`처럼 뒤에 글자가 붙은 폴더는 버전 폴더로 보지 않는다.
- `vNN`은 버전 폴더에 있는 가장 높은 번호에 1을 더한 새 폴더이다. `v02-설명`처럼 뒤에 글자가 붙은 폴더도 번호로 센다. 폴더가 하나도 없으면 `v01`을 만든다.
- 압축 파일의 최상위에는 Eclipse(`eclipse` 폴더 또는 `.app`)와 `workspace-egov`가 들어간다.

## 준비

- JDK 11 이상과 `tar`, `zip` 명령이 필요하다. 저장소 최상위 폴더에서 실행한다.
- 플랫폼 인자는 만들 패키지의 플랫폼이다. 스크립트를 실행하는 운영체제와 달라도 된다.
- `--eclipse`에는 설치를 실행할 Eclipse RCP를 지정한다. 스크립트를 실행하는 운영체제에서 실행되는 것이어야 하고, 패키지에 넣을 Eclipse와 버전이 같아야 한다. `5.1.x`는 세 플랫폼 모두 Eclipse 2026-06 (4.40)이므로 `/Users/EGOV-DEV/v5.1/03-rcp/eclipse-rcp-2026-06/Eclipse-rcp-2026-06.app` 하나를 사용한다.
- `--repository`에는 Eclipse 2026-06용으로 빌드한 업데이트 사이트를 지정한다. 폴더, zip 파일, URL을 쓸 수 있다.

## 명령 예시

### 옵션 없이 실행 (5.1 저장소)

`--eclipse`를 생략하면 저장소 폴더 옆에 있는 Eclipse RCP(`../*.app`)를 사용하고, `--repository`를 생략하면 저장소의 `update` 폴더를 사용한다. 5.1 저장소(`/Users/EGOV-DEV/v5.1/03-rcp/eclipse-rcp-2026-06/egovframe-eclipse-plugins`)에서는 업데이트 사이트를 빌드한 뒤에 플랫폼만 지정하면 된다.

```bash
java tools/build-site.java                       # update 폴더에 업데이트 사이트를 빌드한다
java tools/install-egovframe-plugins.java macos
java tools/install-egovframe-plugins.java linux
java tools/install-egovframe-plugins.java windows
```

### 보관해 둔 업데이트 사이트에서 설치

아래 예시의 `egovframe-plugins-v05`는 설치할 업데이트 사이트의 실제 경로로 바꾼다.

```bash
java tools/install-egovframe-plugins.java macos \
  --repository /Users/EGOV-DEV/v5.1/05-egovframe-plugins/5.1.0-beta/egovframe-plugins-v05
```

```bash
java tools/install-egovframe-plugins.java linux \
  --repository /Users/EGOV-DEV/v5.1/05-egovframe-plugins/5.1.0-beta/egovframe-plugins-v05
```

```bash
java tools/install-egovframe-plugins.java windows \
  --repository /Users/EGOV-DEV/v5.1/05-egovframe-plugins/5.1.0-beta/egovframe-plugins-v05
```

### zip 파일로 된 업데이트 사이트에서 설치

```bash
java tools/install-egovframe-plugins.java macos \
  --repository /Users/EGOV-DEV/v5.1/05-egovframe-plugins/5.1.0-beta/egovframe-plugins-v05.zip
```

### 다른 저장소 폴더에서 실행

저장소 폴더 옆에 Eclipse RCP가 없다면 `--eclipse`로 지정한다.

```bash
java tools/install-egovframe-plugins.java macos \
  --eclipse /Users/EGOV-DEV/v5.1/03-rcp/eclipse-rcp-2026-06/Eclipse-rcp-2026-06.app \
  --repository /Users/EGOV-DEV/v5.1/05-egovframe-plugins/5.1.0-beta/egovframe-plugins-v05
```

### 실행하지 않고 미리 보기

명령 끝에 `--dry-run`을 붙이면 아무것도 만들지 않고, 읽는 곳과 만들 파일, 실행할 명령만 출력한다.

```bash
java tools/install-egovframe-plugins.java macos --dry-run
```

## 옵션

| 옵션 | 설명 | 기본값 |
|---|---|---|
| `--repository` | 설치할 p2 저장소. 폴더, zip 파일, URL | 저장소의 `update` 폴더 |
| `--eclipse` | 설치를 실행할 Eclipse RCP의 실행 파일. macOS에서는 `.app` 폴더를 지정해도 된다. | 저장소 폴더 옆의 Eclipse RCP |
| `--base` | `01-eclipse`와 `06-egovframe-eclipse`가 있는 기준 폴더 | `/Users/EGOV-DEV/v5.1` |
| `--profile` | Eclipse의 p2 프로파일 | Eclipse의 `configuration/config.ini`에 있는 `eclipse.p2.profile` |
| `--dry-run` | 실행하지 않고 할 일만 출력한다. | |
| `-h`, `--help` | 도움말을 출력한다. | |

## 참고

- 실행 도중에 실패하면 새로 만든 `vNN` 폴더를 삭제한다. 업데이트 사이트를 읽을 수 없으면 복사를 시작하기 전에 멈춘다.
- 정리 단계에서 삭제하는 것은 Eclipse의 `configuration/org.eclipse.osgi`, `configuration/org.eclipse.core.runtime`, `configuration/org.eclipse.epp.mpc.ui`, `configuration/*.log`와 workspace의 `.metadata/.lock`, `.metadata/.lock_info`, `.metadata/.log`이다.
- Windows용 패키지에서는 p2가 다시 쓴 설정 파일(`eclipse.ini`, `artifacts.xml`, `config.ini`, `bundles.info`, `platform.xml`)의 줄바꿈을 CRLF로 맞춘다.
- Linux용 `tar.gz`에는 파일 소유자를 `root`로 기록하고, macOS가 덧붙이는 파일(`._*`, `.DS_Store`)은 넣지 않는다.
- macOS에서 `macos` 패키지를 만드는 것까지 확인했다(2026-12-16, Eclipse 2026-06). `linux`와 `windows`는 `5.1.x`에서 실행해 보지 않았고, 스크립트를 Windows·Linux에서 실행하는 것도 확인하지 않았다.
