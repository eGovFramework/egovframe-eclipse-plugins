# 개발환경 패키지 만들기 (4.3.x)

`tools/install-egovframe-plugins.java`는 eGovFrame 플러그인을 설치한 개발환경(Eclipse) 압축 파일을 플랫폼별로 만든다. 이 문서는 `4.3.x` 브랜치(버전 4.3.2)에서 사용하는 명령을 정리한 것이다.

## 하는 일

1. **복사**: `01-eclipse`에 있는 Eclipse와 `workspace-egov`를 `06-egovframe-eclipse`의 새 `vNN` 폴더로 복사한다. `01-eclipse`는 읽기만 한다.
2. **설치**: 복사본에 p2 director로 `update/site.xml`의 피처 11개를 설치한다. *Help > Install New Software*로 설치한 것과 같은 결과가 된다.
3. **정리**: 복사본에서 Eclipse를 실행한 흔적(OSGi 캐시, 로그, 잠금 파일)을 삭제한다.
4. **압축**: 복사본을 압축하고 복사본을 삭제한다. `vNN` 폴더에는 압축 파일만 남는다.

버전은 `egovframework.dev.imp.core/META-INF/MANIFEST.MF`의 `Bundle-Version`에서 읽는다. 버전이 4.3.2이므로 기준 폴더는 `/Users/EGOV-DEV/v4.3`이다.

## 읽는 곳과 만드는 곳

기준 폴더 `/Users/EGOV-DEV/v4.3` 아래의 경로이다.

| 플랫폼 인자 | 읽는 곳 (`01-eclipse`) | 만드는 파일 (`06-egovframe-eclipse`) |
|---|---|---|
| `macos` | `macOS-AArch64/eGovFrameDev-4.3.2-macOS-AArch64.app`<br>`macOS-AArch64/workspace-egov` | `macOS-AArch64/4.3.2/vNN/eGovFrameDev-4.3.2-macOS-AArch64.zip` |
| `linux` | `Linux-64bit/eGovFrameDev-4.3.2-Linux-64bit/eclipse`<br>`Linux-64bit/eGovFrameDev-4.3.2-Linux-64bit/workspace-egov` | `Linux-64bit/4.3.2/vNN/eGovFrameDev-4.3.2-Linux-64bit.tar.gz` |
| `windows` | `Windows-64bit/eGovFrameDev-4.3.2-Windows-64bit/eclipse`<br>`Windows-64bit/eGovFrameDev-4.3.2-Windows-64bit/workspace-egov` | `Windows-64bit/4.3.2/vNN/eGovFrameDev-4.3.2-Windows-64bit.zip` |

- 버전 폴더는 플랫폼 폴더에 있는 `4.3.N` 폴더 중에서 패치 버전이 가장 높은 것을 사용한다. 하나도 없으면 `4.3.2` 폴더를 만든다.
- `vNN`은 버전 폴더에 있는 가장 높은 번호에 1을 더한 새 폴더이다. `v02-설명`처럼 뒤에 글자가 붙은 폴더도 번호로 센다. `v02`까지 있다면 `v03`을 만든다.
- 압축 파일의 최상위에는 Eclipse(`eclipse` 폴더 또는 `.app`)와 `workspace-egov`가 들어간다.

## 준비

- JDK 11 이상과 `tar`, `zip` 명령이 필요하다. 저장소 최상위 폴더에서 실행한다.
- 플랫폼 인자는 만들 패키지의 플랫폼이다. 스크립트를 실행하는 운영체제와 달라도 된다. macOS에서 세 플랫폼을 모두 만들 수 있다.
- `--eclipse`에는 설치를 실행할 Eclipse RCP를 지정한다. 스크립트를 실행하는 운영체제에서 실행되는 것이어야 하고, 패키지에 넣을 Eclipse와 버전이 같아야 한다.
- `--repository`에는 같은 Eclipse 버전용으로 빌드한 업데이트 사이트를 지정한다. 폴더, zip 파일, URL을 쓸 수 있다.

| 플랫폼 인자 | Eclipse 버전 | `--eclipse` | `--repository` |
|---|---|---|---|
| `macos` | 2024-09 (4.33) | `/Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-09/eclipse-rcp-2024-09.app` | `/Users/EGOV-DEV/v4.3/05-egovframe-plugins/eclipse-2024-09/4.3.2/egovframe-plugins-vNN` |
| `linux`, `windows` | 2024-03 (4.31) | `/Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-03/eclipse-rcp-2024-03.app` | `/Users/EGOV-DEV/v4.3/05-egovframe-plugins/eclipse-2024-03/4.3.2/egovframe-plugins-vNN` |

## 명령 예시

아래 예시의 `egovframe-plugins-v02`는 설치할 업데이트 사이트의 실제 폴더 이름으로 바꾼다.

### macOS-AArch64

```bash
java tools/install-egovframe-plugins.java macos \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-09/eclipse-rcp-2024-09.app \
  --repository /Users/EGOV-DEV/v4.3/05-egovframe-plugins/eclipse-2024-09/4.3.2/egovframe-plugins-v02
```

### Linux-64bit

```bash
java tools/install-egovframe-plugins.java linux \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-03/eclipse-rcp-2024-03.app \
  --repository /Users/EGOV-DEV/v4.3/05-egovframe-plugins/eclipse-2024-03/4.3.2/egovframe-plugins-v02
```

### Windows-64bit

```bash
java tools/install-egovframe-plugins.java windows \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-03/eclipse-rcp-2024-03.app \
  --repository /Users/EGOV-DEV/v4.3/05-egovframe-plugins/eclipse-2024-03/4.3.2/egovframe-plugins-v02
```

### 실행하지 않고 미리 보기

명령 끝에 `--dry-run`을 붙이면 아무것도 만들지 않고, 읽는 곳과 만들 파일, 실행할 명령만 출력한다.

```bash
java tools/install-egovframe-plugins.java windows \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-03/eclipse-rcp-2024-03.app \
  --repository /Users/EGOV-DEV/v4.3/05-egovframe-plugins/eclipse-2024-03/4.3.2/egovframe-plugins-v02 \
  --dry-run
```

### zip 파일로 된 업데이트 사이트에서 설치

```bash
java tools/install-egovframe-plugins.java linux \
  --eclipse /Users/EGOV-DEV/v4.3/03-rcp/eclipse-rcp-2024-03/eclipse-rcp-2024-03.app \
  --repository /Users/EGOV-DEV/v4.3/05-egovframe-plugins/eclipse-2024-03/4.3.2/egovframe-plugins-v02.zip
```

### 옵션 없이 실행

`--eclipse`를 생략하면 저장소 폴더 옆에 있는 Eclipse RCP(`../*.app`)를 사용하고, `--repository`를 생략하면 저장소의 `update` 폴더를 사용한다. 그러므로 브랜치별 전용 저장소에서 `update` 폴더에 빌드 결과가 있다면 플랫폼만 지정해도 된다.

```bash
# 4.3 macOS 저장소 (Eclipse 2024-09)
java tools/install-egovframe-plugins.java macos

# 4.3 Windows·Linux 저장소 (Eclipse 2024-03)
java tools/install-egovframe-plugins.java linux
java tools/install-egovframe-plugins.java windows
```

## 옵션

| 옵션 | 설명 | 기본값 |
|---|---|---|
| `--repository` | 설치할 p2 저장소. 폴더, zip 파일, URL | 저장소의 `update` 폴더 |
| `--eclipse` | 설치를 실행할 Eclipse RCP의 실행 파일. macOS에서는 `.app` 폴더를 지정해도 된다. | 저장소 폴더 옆의 Eclipse RCP |
| `--base` | `01-eclipse`와 `06-egovframe-eclipse`가 있는 기준 폴더 | `/Users/EGOV-DEV/v4.3` |
| `--profile` | Eclipse의 p2 프로파일 | Eclipse의 `configuration/config.ini`에 있는 `eclipse.p2.profile` |
| `--dry-run` | 실행하지 않고 할 일만 출력한다. | |
| `-h`, `--help` | 도움말을 출력한다. | |

## 참고

- 실행 도중에 실패하면 새로 만든 `vNN` 폴더를 삭제한다. 업데이트 사이트를 읽을 수 없으면 복사를 시작하기 전에 멈춘다.
- 정리 단계에서 삭제하는 것은 Eclipse의 `configuration/org.eclipse.osgi`, `configuration/org.eclipse.core.runtime`, `configuration/org.eclipse.epp.mpc.ui`, `configuration/*.log`와 workspace의 `.metadata/.lock`, `.metadata/.lock_info`, `.metadata/.log`이다.
- Windows용 패키지에서는 p2가 다시 쓴 설정 파일(`eclipse.ini`, `artifacts.xml`, `config.ini`, `bundles.info`, `platform.xml`)의 줄바꿈을 CRLF로 맞춘다.
- Linux용 `tar.gz`에는 파일 소유자를 `root`로 기록하고, macOS가 덧붙이는 파일(`._*`, `.DS_Store`)은 넣지 않는다.
- macOS에서 세 플랫폼의 패키지를 만드는 것까지 확인했다(2026-12-16). Linux·Windows용 패키지를 해당 운영체제에서 실행해 보는 것과, 스크립트를 Windows·Linux에서 실행하는 것은 확인하지 않았다.
