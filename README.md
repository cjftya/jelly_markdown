# JellyMarkDown (v1.0)

<p align="left">
  <img src="app/src/main/res/mipmap-xxxhdpi/icon.png" width="96" height="96" alt="JellyMarkDown Icon" />
</p>

Android에서 Markdown 문서를 읽고 편집하는 앱이에요. AI가 생성한 긴 문서나 메모를 열고, 목차로 원하는 구간을 찾아 내용을 수정할 수 있어요.

### 📥 릴리즈 APK 바로 다운로드
- **[📦 jelly_markdown_v1.0_release.apk 다운로드](https://github.com/cjftya/jelly_markdown/raw/main/releases/jelly_markdown_v1.0_release.apk)** ([저장소 내 파일 보기](releases/jelly_markdown_v1.0_release.apk))

---

## 주요 기능

- **Markdown 읽기**: CommonMark 기반 렌더링과 WebView 미리보기를 제공해요.
- **파일 열기**: Android 시스템 파일 선택기로 `.md`, `.markdown` 파일을 열 수 있어요.
- **다른 앱에서 열기**: 파일 앱 등에서 전달한 문서를 `ACTION_VIEW`로 받아요.
- **목차 탐색**: 문서 제목을 추출해 하단 시트에 표시하고, 선택한 제목으로 이동해요.
- **원문 편집과 저장**: Markdown 원문을 수정하고 원본 파일에 저장해요. 저장에 실패하면 재시도하거나 다른 이름으로 저장할 수 있어요.
- **읽던 위치 복원**: 읽기·편집 모드 전환과 테마 변경 시 제목 위치 또는 스크롤 비율을 활용해 위치를 복원해요.
- **테마 설정**: 라이트·다크 모드, 배경색과 글자색의 HEX 설정, 색상 미리보기와 대비 경고를 제공해요.
- **파일 공유**: Android 공유 메뉴로 현재 Markdown 파일을 다른 앱에 전달해요.

## 사용 방법

1. 앱을 실행하고 **Open File**을 눌러 Markdown 파일을 선택해요.
2. 문서를 읽거나 **TOC**에서 원하는 제목으로 이동해요. 화면 확대·축소도 가능해요.
3. **Edit**에서 원문을 수정하고 **Save**로 저장해요. **Cancel**을 누르면 변경 내용이 있을 때 폐기 여부를 확인해요.
4. **Settings**에서 화면 모드와 색상을 조절하고, **Share**로 현재 파일을 공유해요.

파일 접근은 Android Storage Access Framework(SAF)를 사용해요. Google Drive처럼 시스템 파일 선택기에 노출되는 저장소도 선택할 수 있지만, 실제 열기·저장은 해당 제공자의 접근 권한과 네트워크 상태에 따라 달라져요. 별도의 Google Drive API를 직접 연동하는 방식은 아니에요.

## Markdown 지원 범위

CommonMark 기본 문법을 사용해요. 제목, 문단, 강조, 목록, 인용문, 링크, 인라인 코드와 코드 블록 등을 렌더링해요.

- GFM 표·작업 목록·취소선 확장, 수식, Mermaid, 코드 구문 강조는 현재 별도 구현이 없어요.
- 문서 안의 원시 HTML은 실행하지 않고 이스케이프해요.
- 문서 기준 경로가 설정되어 있지 않고 WebView의 파일·콘텐츠 접근이 비활성화되어 있어, 상대 경로 이미지나 로컬 첨부파일 표시는 지원 범위에 포함되지 않아요.
- 파일은 UTF-8로 읽고 저장해요.
- 파일 선택기에 일반 텍스트가 보이더라도, 실제 문서 형식 검사는 확장자(`.md`, `.markdown`) 또는 Markdown MIME 유형을 기준으로 해요.

## 개발 환경

| 항목 | 저장소 설정 |
| --- | --- |
| 앱 언어 | Java |
| UI | XML Layout, AppCompat, Material Components |
| 최소 Android 버전 | Android 8.0 / API 26 |
| Compile SDK | API 36, minor API level 1 |
| Target SDK | API 36 |
| Gradle | 9.3.1 (Wrapper) |
| Android Gradle Plugin | 9.1.1 |
| Gradle 데몬 JDK | 21 |
| Java 소스·타깃 호환성 | 11 |
| Markdown 파서 | CommonMark 0.24.0 |

Gradle 데몬 실행용 JDK와 앱 소스의 Java 호환성 수준은 별도 설정이에요.

## 빌드 및 실행

### Android Studio

1. 저장소를 복제해요.

   ```bash
   git clone https://github.com/cjftya/jelly_markdown.git
   cd jelly_markdown
   ```

2. 해당 Android Gradle Plugin 버전을 지원하는 Android Studio에서 프로젝트 루트를 열어요.
3. Gradle용 JDK 21과 프로젝트의 Compile SDK에 맞는 Android SDK를 준비하고 Gradle Sync를 실행해요.
4. API 26 이상의 기기 또는 에뮬레이터를 선택해 `app`을 실행해요.

### 명령줄

Android SDK 경로를 `local.properties`의 `sdk.dir` 또는 `ANDROID_HOME`으로 설정한 뒤 실행해요. 최초 빌드에는 Gradle과 의존성을 내려받을 네트워크 연결이 필요해요.

**Linux / macOS**

```bash
bash ./gradlew :app:assembleRelease
bash ./gradlew :app:assembleDebug
bash ./gradlew :app:testDebugUnitTest
```

**Windows PowerShell**

```powershell
.\gradlew.bat :app:assembleRelease
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

### APK 다운로드 및 기기 설치

- **GitHub에서 Release APK 바로 다운로드**: [jelly_markdown_v1.0_release.apk](https://github.com/cjftya/jelly_markdown/raw/main/releases/jelly_markdown_v1.0_release.apk)
- **생성된 Release APK 경로**: `app/build/outputs/apk/release/app-release.apk` (또는 `releases/jelly_markdown_v1.0_release.apk`)
- **생성된 Debug APK 경로**: `app/build/outputs/apk/debug/app-debug.apk`
- **ADB 연결 기기에 직접 설치**:
  ```powershell
  adb install -r releases\jelly_markdown_v1.0_release.apk
  ```
- 또는 APK 파일을 Android 기기에서 다운로드한 뒤 파일 관리자에서 바로 실행하여 설치할 수 있어요.

## 코드 구조

앱 코드는 `app/src/main/java/com/core/jellymarkdown/`에 있어요.

| 경로 | 역할 |
| --- | --- |
| `MainActivity.java` | 화면 구성, 사용자 동작과 외부 파일 열기 처리 |
| `document/` | 문서 세션, 비동기 작업 실행, 로드·저장·렌더링 유스케이스 |
| `data/` | ContentResolver 기반 파일 입출력, URI 권한과 최근 문서 정보 관리 |
| `manager/` | 파일 선택기, 편집 화면, 메뉴, 설정과 WebView 제어 |
| `model/` | 문서 상태, 목차 항목과 스크롤 위치 |
| `theme/` | 테마 설정 저장과 화면 색상 적용 |
| `render/` | 제목 앵커 ID 정책 |
| `util/` | Markdown 렌더링과 목차 추출 |
| `ui/` | 목차 하단 시트 |

단위 테스트는 `app/src/test/`에 있으며, 제목 앵커와 목차 추출 테스트를 포함해요. 기기 테스트 코드는 `app/src/androidTest/`에 있어요.
