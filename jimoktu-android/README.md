# 지목투 — 지(도)·목(표)·투(두리스트) (Android 앱 & 위젯)

**지목투**는 오늘 할 일과 인생의 최종 목표를 한 앱에서 보는 **목표 설정 투두리스트** Android 앱입니다(바탕화면 4x2 위젯 포함).
`miniapps/todo-priority/index.html`의 화면과 목표·점수·1·2·3순위 투두 구조를 네이티브 Android(Kotlin + XML View)로 구현했습니다.

- 앱 ID: `com.todaypriority.planner`
- 앱 표시 이름: **지목투** (스토어 이름: 지목투 — 지(도)·목(표)·투(두리스트))
- 버전: `1.0.0` (versionCode 1)
- 최소 지원: Android 8.0 (API 26) / 대상: Android 16 (API 36)
- 개인정보·직장명 등 개인 정보는 **한 글자도 포함하지 않은** 범용 앱입니다.
- 서버·계정·광고·분석 SDK 없음, 요청 권한 없음, 모든 데이터는 기기 내부 `SharedPreferences`에만 저장됩니다.

---

## 1. 기능

화면은 위쪽 탭으로 **오늘** / **감사 일기** / **생각 조각** / **최종 목표** 네 개로 나뉘고, 탭을 누르거나 화면을 좌우로 넘겨 이동합니다. (감사 일기·생각 조각은 `JournalStore.kt`에 기기에만 저장하며, 생각 조각 페이지 제목은 직접 바꿀 수 있습니다.)

| 기능 | 설명 |
|---|---|
| 네 화면 탭 | `오늘` · `감사 일기` · `생각 조각` · `최종 목표`를 탭으로 누르거나 좌우로 넘겨 이동 |
| 나의 목표 배너 | 상단 히어로 배너에 큰 목표를 직접 적어 고정. 목표가 없으면 안내문과 흰 입력칸이 바로 열려 있고, 저장한 뒤에는 "✏️ 수정" 배지를 눌러 언제든 고칠 수 있음 (빠른 선택 칩 4개 포함) |
| 오늘의 목표 달성 점수 | 매일 1~10점을 누르고 현재 상태 메모를 남기면 바로 저장 |
| 연속 기록과 7일 추이 | `🔥 연속 N일째`와 최근 7일 점수 막대, 7일 평균을 보여 줌 |
| 1·2·3순위 투두 | 목표를 위한 오늘의 할 일을 추가할 때 순위(1·2·3순위)와 메모 선택, 목록은 1순위부터 정렬 |
| 순위 즉시 변경 | 목록의 순위 배지(1순위 등)를 누르면 1→2→3순위로 순환 |
| 진행률 | 상단 히어로 카드에 남은 개수, 완료/전체, 진행 바 |
| **최종 목표 여러 개** | `1.`, `2.`, `3.` 번호가 자동으로 붙는 최종 목표를 추가·수정·삭제 |
| **진행 현황 메모** | 목표마다 여러 줄 메모 + `[저장]` 버튼 + `저장됨 ✓` 표시(타이핑하는 대로 자동 저장) |
| **달별 점수 막대 그래프** | 목표마다 1~12월 세로 막대 12개(막대 위에 점수, 누른 달 강조)와 그 달의 1~10점 버튼. 점수를 누르면 막대가 바로 올라감 |
| **맨 위 종합 점수** | 모든 최종 목표를 합친 이번 달 평균 점수·기록한 목표 수·총점과 1~12월 평균 막대. 목표에서 점수를 바꾸면 즉시 다시 계산 |
| **색(포인트) 13가지** | 코랄·레드·네이비·차콜블랙·세이지그린·스카이블루·라일락·로즈핑크 + 파스텔 5(베이비핑크·라벤더·민트·버터피치·소다하늘). 탭하면 앱 전체 포인트 색이 바로 바뀜 |
| **배경 4가지** | 화이트 · 크림 · 파스텔(고른 포인트 색으로 물드는 배경) · 다크. 배경을 바꾸면 페이지 바탕·카드 색·글자색이 함께 바뀜 |
| **홈 화면 위젯 (4x2)** | 상단에 나의 목표 문구, 그 아래 오늘 남은 일을 1순위 → 2순위 → 3순위 순으로 최대 3개 표시. **위젯에서 항목을 누르면 앱을 열지 않고 바로 완료 체크**. 고른 색의 포인트가 위젯에도 반영(배경이 다크면 위젯도 다크) |
| 쉬어가는 날 푸터 | 화면 맨 아래 "🌿 쉴 땐 푹 쉬자 — 잘 쉬어야 더 멀리 간다" 문구와 오늘은 쉬어가는 날 체크 |
| 카톡 공유 | 화면 맨 아래 **[📤 카톡·친구에게 공유하기]** — 누르면 안드로이드 공유 시트로 카톡·문자에 지목투 주소(`https://dkalxkqnf.github.io/apps/todo/`)를 보냄 |
| 엣지투엣지 | Android 15/16 시스템 바 인셋 대응 |

### 색·배경이 바뀌는 방식

- `ThemeStore.kt`가 포인트 색 13가지와 배경 4가지를 `SharedPreferences`(`theme_prefs`)에 저장합니다.
- 화면을 칠할 때는 `res/values/colors.xml`의 기준 색(`@color/key`, `@color/fill` …)으로 칠해진 뷰만 골라 계산된 색으로 바꿉니다. 히어로는 따로 그라데이션을 만들어 넣고, 파스텔 색에서는 히어로 글자를 짙은 색으로 자동 전환해 대비를 지킵니다.
- 그래서 다크 배경을 고르면 카드·입력칸·점수 칩까지 한 번에 어두워지고, 파스텔 배경을 고르면 고른 포인트 색으로 페이지 전체가 물듭니다.

### 위젯 동작

- `PriorityWidgetProvider` (`app/src/main/java/com/todaypriority/planner/widget/PriorityWidgetProvider.kt`)
- 위젯 레이아웃 `res/layout/widget_priority.xml` (4x2, `targetCellWidth=4`, `targetCellHeight=2`, 최소 250×110dp, 크기 조절 가능)
- 위젯 항목을 탭 → 브로드캐스트(`ACTION_TOGGLE`) → `TodoStore.toggle()` → 저장 → `updateAll()`로 모든 위젯 즉시 갱신
- 앱에서 할 일을 추가·수정·삭제하면 `PriorityWidgetProvider.updateAll(context)`로 위젯이 바로 갱신됨
- 헤더(제목·날짜)와 푸터("앱 열기 →")를 누르면 앱 실행
- 위젯이 비면 "오늘의 할 일을 추가해 보세요" / "오늘 할 일을 모두 끝냈어요!" 표시

---

## 2. 폴더 구조

```
playstore_todo_widget/
├── .github/workflows/build-android.yml     # GitHub Actions: APK/AAB 자동 빌드
├── README.md                               # 이 문서
├── privacy.html                            # 개인정보처리방침 (GitHub Pages 루트용)
├── docs/
│   ├── index.html                          # 개인정보처리방침 (Pages /docs 설정용, privacy.html과 동일)
│   └── privacy.html
├── store_listing.md                        # 스토어 등록 문구 초안 + 출시 체크리스트
├── store_assets/
│   ├── icon_512.png                        # 플레이스토어 앱 아이콘 (512×512)
│   ├── feature_graphic_1024x500.png        # 스토어 상단 그래픽 (1024×500)
│   └── widget_preview_600x300.png          # 위젯 미리보기 원본
├── tools/
│   └── generate_assets.py                  # 아이콘·그래픽 재생성 스크립트 (Pillow)
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── .gitignore
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/todaypriority/planner/
        │   ├── MainActivity.kt             # 메인 화면 (탭·목표·점수·목록·최종 목표·막대 그래프·색/배경)
        │   ├── TodoItem.kt                 # 할 일 데이터 모델 (JSON 직렬화)
        │   ├── TodoStore.kt                # SharedPreferences 저장소
        │   ├── GoalStore.kt                # 나의 목표·날짜별 점수·최종 목표·달별 점수 저장소
        │   ├── ThemeStore.kt               # 포인트 색 13 · 배경 4 저장 및 화면 색 적용
        │   ├── PriorityStyle.kt            # 순위별 배지 색상 매핑
        │   └── widget/
        │       └── PriorityWidgetProvider.kt  # AppWidgetProvider (4x2 위젯)
        └── res/
            ├── layout/
            │   ├── activity_main.xml       # 메인 화면 (탭·색/배경·종합 점수 카드)
            │   ├── item_todo.xml           # 할 일 한 줄
            │   ├── item_final_goal.xml     # 최종 목표 카드 (메모·달별 막대 그래프·점수)
            │   ├── dialog_goal.xml         # 나의 목표 수정 창 (빠른 선택 칩 포함)
            │   └── widget_priority.xml     # 4x2 위젯 레이아웃 (상단 나의 목표 표시)
            ├── drawable/                   # 그라데이션·라운드 배경·체크박스·배지·위젯 배경·아이콘 벡터
            ├── values/                     # 라이트 색상, 문자열, 테마
            ├── values-night/               # 다크 색상, 테마
            ├── xml/todo_widget_info.xml    # 위젯 메타데이터 (4x2)
            ├── mipmap-anydpi-v26/          # 어댑티브 아이콘 (ic_launcher, ic_launcher_round)
            └── mipmap-*/                   # 레거시 런처 아이콘 PNG (48~192px)
```

---

## 3. GitHub에 올리고 무료로 빌드하기

이 환경에는 Android SDK가 없으므로, GitHub Actions가 대신 빌드합니다. (GitHub 공개 저장소는 Actions·Artifacts 무료)

### 3-1. 저장소 올리기

```bash
cd playstore_todo_widget
git init -b main
git add .
git commit -m "오늘의 우선순위 플래너 Android 앱 최초 커밋"
git remote add origin https://github.com/dkalxkqnf/dkalxkqnf.git   # 저장소 주소에 맞게
git push -u origin main
```

> `dkalxkqnf` 계정 아래 새 저장소(예: `dkalxkqnf`)를 먼저 만들고 위 주소로 푸시하면 됩니다.
> 저장소 이름이 다르다면 아래 3-4의 개인정보처리방침 URL에서 `dkalxkqnf` 부분만 바꾸세요.

### 3-2. 자동 빌드 확인

- `main`에 푸시하면 `.github/workflows/build-android.yml`이 자동 실행됩니다.
- Actions 탭 → **Build Android APK & AAB** → 실행 → **Artifacts**에서 내려받기:
  - `today-priority-debug-apk` → `today-priority-debug.apk` (기기에 설치해 테스트)
  - `today-priority-release-apk` → `today-priority-release.apk`
  - `today-priority-release-aab` → `today-priority-release.aab` (Play Console 업로드용)
- 수동 실행: Actions → Build Android APK & AAB → **Run workflow**

워크플로 동작: JDK 17 → Android SDK(`platforms;android-36`, `build-tools;36.0.0`, `platform-tools`) → Gradle 8.11.1 → `assembleDebug` → `assembleRelease` + `bundleRelease` → 산출물 업로드.

### 3-3. 업로드 키스토어(Play 서명) 시크릿 설정 — 출시용

시크릿이 없으면 테스트용 **debug 키**로 서명되므로 Play Console에는 업로드할 수 없습니다. 출시 전에 아래 한 번만 해 주세요.

1) 내 컴퓨터(JDK 설치 환경)에서 업로드 키스토어 생성:

```bash
keytool -genkeypair -v -keystore upload-keystore.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "강력한비밀번호1" -keypass "강력한비밀번호1" \
  -dname "CN=Today Priority Planner, OU=App, O=Today Priority, L=Seoul, C=KR"
```

2) base64로 변환 (macOS는 `base64 -i upload-keystore.jks | tr -d '\n' > keystore.b64`, Windows PowerShell은 `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload-keystore.jks")) | Out-File keystore.b64 -Encoding ascii`):

```bash
base64 -w 0 upload-keystore.jks > keystore.b64
```

3) GitHub 저장소 → Settings → Secrets and variables → Actions → **New repository secret** 4개 등록:

| Secret 이름 | 값 |
|---|---|
| `KEYSTORE_BASE64` | `keystore.b64` 파일 내용 전체 |
| `KEYSTORE_PASSWORD` | 키스토어 비밀번호 (`강력한비밀번호1`) |
| `KEY_ALIAS` | `upload` |
| `KEY_PASSWORD` | 키 비밀번호 (위 예시처럼 키스토어와 동일하게) |

4) Actions를 다시 실행하면 release AAB가 업로드 키로 서명되어 나옵니다.

> `upload-keystore.jks`와 `.b64` 파일은 저장소에 절대 커밋하지 마세요(`.gitignore`에 `*.jks`/`*.keystore` 포함). 분실하면 Play 앱 업데이트가 어려워지니 따로 백업해 두세요.

### 3-4. 개인정보처리방침 GitHub Pages 올리기

- 저장소 → Settings → Pages → Branch: `main`, 폴더: **`/docs`** → Save
- 잠시 뒤 아래 주소가 열립니다: `https://dkalxkqnf.github.io/dkalxkqnf/privacy.html`
  (Pages를 `/ (root)`로 설정해도 루트의 `privacy.html` 덕분에 같은 주소로 열립니다.)
- Play Console → 앱 콘텐츠 → 개인정보처리방침에 위 URL 입력

**출시 전 꼭 바꿀 것 (딱 한 곳):** `privacy.html`(그리고 `docs/index.html`, `docs/privacy.html`)의
`여기에 문의 이메일을 입력하세요`를 실제 수신 가능한 이메일로 바꿔 주세요. `store_listing.md`의 개발자 연락처도 같은 주소로.

---

## 4. 스토어 출시 순서 (요약)

1. 위 3-1 ~ 3-4 실행 (푸시 → 빌드 성공 → 시크릿 등록 → 재빌드 → Pages 켜기)
2. Play Console → **앱 만들기** → 앱 이름 `지목투 — 지(도)·목(표)·투(두리스트)`, 기본 언어 한국어, 앱(무료)
3. `store_listing.md`의 문구를 각 항목에 붙여넣기 (앱 이름 / 짧은 설명 / 자세한 설명 / 출시 노트)
4. 스토어 등록정보: 아이콘 `store_assets/icon_512.png`, 상단 그래픽 `store_assets/feature_graphic_1024x500.png`, 스크린샷 2장 이상(디버그 APK 설치 후 실제 화면 촬영)
5. 앱 콘텐츠: 개인정보처리방침 URL, 광고 없음, 콘텐츠 등급 설문(전체 이용가), 데이터 안전(수집/공유 없음), 계정 생성 없음
6. 프로덕션 → **새 버전 만들기** → `today-priority-release.aab` 업로드 → 검토 제출

---

## 5. 참고 사항

- **개인정보 배제**: 본 프로젝트에는 특정 개인의 이름, 직장명, 수영장, 브랜드 등 어떤 개인 정보도 들어 있지 않습니다. 이후 커밋에서도 개인 정보를 넣지 마세요.
- **테스트 설치**: `today-priority-debug.apk`를 Android 기기에 옮겨 설치(설정 → 출처를 알 수 없는 앱 허용) → 홈 화면 빈 곳 길게 누르기 → 위젯 → "지목투 위젯" 추가.
- **디자인 재생성**: `python3 tools/generate_assets.py` (Pillow + numpy 필요, 한글 폰트 Noto Sans CJK KR 사용)
- **빌드 도구 버전**: AGP 8.10.1 · Gradle 8.11.1 · Kotlin 2.1.21 · JDK 17 · compileSdk/targetSdk 36 · minSdk 26
- **앱 ID 변경을 원하면** `app/build.gradle.kts`의 `namespace`와 `applicationId`, 그리고 `PriorityWidgetProvider.kt`의 `ACTION_TOGGLE` 문자열을 함께 바꾸세요.
- **버전 올리기**: `app/build.gradle.kts`의 `versionCode`(정수, 매 업로드마다 +1)와 `versionName` 수정.
