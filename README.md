<div align="center">

<img src=".github/assets/logo.png" width="120" alt="Walklog 로고: 검은 판 위에 크림색으로 그린, 끝이 열린 칠각형 코스" />

# Walklog

*Record your walk. Pin your photos. Share the way.*

GPS로 산책 경로를 기록하고, 찍은 사진을 지도 위 촬영 위치에 핀으로 꽂아 하나의 코스로 공유하는 Android 앱입니다.

<img src="https://img.shields.io/badge/Kotlin-2.4-1A1A1A?style=flat&logo=kotlin&logoColor=F5EFE6" alt="Kotlin 2.4" />
<img src="https://img.shields.io/badge/Jetpack_Compose-1A1A1A?style=flat&logo=jetpackcompose&logoColor=F5EFE6" alt="Jetpack Compose" />
<img src="https://img.shields.io/badge/Firebase-1A1A1A?style=flat&logo=firebase&logoColor=F5EFE6" alt="Firebase" />

**Team 뫱뿌볼** · 안재인 · 인지환 · 황대경

</div>

## 📱 화면

<table align="center">
  <tr>
    <td align="center"><img src=".github/assets/screen-home.jpg" width="130" alt="홈: 오늘 위젯, 내 로그 · 보관함 위젯, 최근 로그 카드" /></td>
    <td align="center"><img src=".github/assets/screen-log-edit.jpg" width="130" alt="로그 수정: 코스 지도 위 사진 핀, 걸은 시간 · 거리 · 사진 수, 사진 목록, 제목 · 설명 · 태그 입력" /></td>
    <td align="center"><img src=".github/assets/screen-log-detail.jpg" width="130" alt="로그 상세: 대표 사진 위 제목, 작성자와 글, 사진 핀이 꽂힌 코스, 걸은 시간 · 거리, 사진 모음" /></td>
    <td align="center"><img src=".github/assets/screen-map.jpg" width="130" alt="지도: 카카오맵 위 사진 핀이 꽂힌 한강공원 코스와 따라 걷기 카드" /></td>
    <td align="center"><img src=".github/assets/screen-explore.jpg" width="130" alt="탐색: 이번 주 인기 · 단풍 · 야경 · 한강 · 골목 같은 필터와 코스 카드 목록" /></td>
  </tr>
  <tr>
    <td align="center"><sub>홈</sub></td>
    <td align="center"><sub>로그 수정</sub></td>
    <td align="center"><sub>로그 상세</sub></td>
    <td align="center"><sub>지도</sub></td>
    <td align="center"><sub>탐색</sub></td>
  </tr>
</table>

## ✨ 주요 기능

- **경로 기록**: "오늘의 로그"에서 기록을 시작하면 GPS로 걸은 길을 남깁니다. 앱을 나가도 알림을 띄운 채 계속 기록하고, 멈출 땐 확인 창을 거칩니다.
- **로그 남기기**: 오늘(또는 어제) 걸은 시간대를 골라 코스로 만들고, 갤러리에서 고른 사진을 찍은 위치에 맞춰 코스 위에 핀으로 꽂습니다. 위치가 없는 사진은 코스를 누르거나 주소로 찾아 놓고, 글 · 태그 · 공개 범위를 정해 올립니다.
- **로그 상세**: 코스 지도와 걸은 시간 · 거리를 보고, 사진을 한 장씩 넘겨 봅니다.
- **탐색 · 검색**: 이번 주 인기 · 단풍 · 야경 같은 주제로 로그를 둘러보고, 장소나 로그 이름으로 찾습니다. 마음에 드는 로그엔 좋아요를 누르고 보관함에 담습니다.
- **따라 걷기**: 로그의 코스를 지도에 띄워 따라 걸으며 남은 거리와 다음 사진까지 거리를 봅니다.
- **홈 · 내 정보**: 홈에서 내 로그 · 보관함 · 프로필을 보고, 설정에서 위치 권한 · 기본 공개 범위 · 언어(한국어 · English)를 바꿉니다.
- **온보딩**: 이메일이나 Google로 로그인합니다. 처음 가입하면 프로필을 만들고, 정확한 위치 · 항상 허용까지 켜야 시작합니다.

## 📦 APK

제출용 APK는 GitHub Releases [v1.0.0](https://github.com/anjaein/WalkLog/releases/tag/v1.0.0)에 올려 두었습니다. ([WalkLog-v1.0.0.apk 바로 받기](https://github.com/anjaein/WalkLog/releases/download/v1.0.0/WalkLog-v1.0.0.apk))

- Android 7.0(API 24) 이상 폰에서 파일을 열어 설치합니다. "출처를 알 수 없는 앱"을 허용하라는 안내가 나오면 허용합니다.
- 진짜 Firebase(`walklog-e37fa`)에 붙어서, 가입과 위치 권한 설정을 마치면 미리 넣어 둔 시연용 로그와 사진이 보입니다.
- 다른 노트북에서 빌드한 WalkLog가 폰에 있으면 서명이 달라 설치되지 않습니다. 먼저 지우고 설치하세요.

## 🛠️ Tech Stack

- **App**: Kotlin 2.4, Jetpack Compose (Compose BOM 2026.02), Navigation Compose 2.10, Coil 3(이미지 불러오기)
- **지도**: 카카오맵 SDK 2.15, 주소 검색은 카카오 로컬 API
- **위치**: Fused Location Provider (play-services-location 21.4), 기록 중엔 포그라운드 서비스 + 알림
- **사진**: 갤러리에서 고르기 (카메라 촬영 없음)
- **Backend**: Firebase Auth(이메일 · Google 로그인, Google은 Credential Manager), Cloud Firestore(asia-northeast3), Firebase BOM 35.2
- **사진 저장**: Firebase 에뮬레이터를 쓸 땐 에뮬레이터 Storage, 진짜 Firebase에 붙을 땐 Cloudinary(무료, 비서명 업로드)
- **언어**: 한국어 · English (시스템 설정을 따르거나 설정 화면에서 고르기)

## 🏗️ 인프라

![WalkLog 인프라 구성도: 앱 → data/ Repository → Firebase Auth · Firestore · 사진 저장, 카카오맵 SDK](.github/assets/walklog-infra.png)

<sub>그림을 고칠 땐 원본 [`.github/assets/walklog-infra.drawio`](.github/assets/walklog-infra.drawio)를 draw.io에서 열어 고친 뒤, 같은 이름의 PNG로 다시 내보내 주세요.</sub>

- 화면은 `data/`의 Repository만 부르고, 어떤 서비스가 붙는지는 `data/AppContainer.kt`가 정합니다.
- **개발**: 각자 노트북의 Firebase Local Emulator Suite(Auth · Firestore · Storage)에 붙습니다.
- **맞춰 보기 · 시연**: 진짜 Firebase(Spark 요금제, 프로젝트 `walklog-e37fa`) + 사진은 Cloudinary. Releases의 APK도 여기에 붙습니다.
- 전환은 `android/local.properties`의 `USE_EMULATOR`(true = 에뮬레이터, false = 진짜 Firebase + Cloudinary).
- 자체 서버 · Cloud Functions는 없습니다. 좋아요 수 · 저장 수 같은 값은 앱이 Firestore 트랜잭션으로 함께 바꿉니다.

| `firebase/` 파일 | 역할 |
| --- | --- |
| `.firebaserc` | 기본 Firebase 프로젝트(`walklog-e37fa`) |
| `firebase.json` | 진짜 Firebase에 배포하는 설정(보안 규칙 · 색인) |
| `firebase.emulator.json` | 로컬 에뮬레이터 설정(포트, 개발용 규칙) |
| `firestore.rules` · `storage.rules` | 배포용 보안 규칙(`storage.rules`는 Storage를 안 써서 전부 막아 두고 올리지 않음) |
| `firestore.dev.rules` · `storage.dev.rules` | 에뮬레이터 전용 규칙(전부 허용) |
| `firestore.indexes.json` | Firestore 복합 색인 |
| `connect-device.sh` | 기기에서 127.0.0.1로 에뮬레이터에 닿게 포트 잇기(adb reverse) |
| `seed/` · `SEED.md` | 에뮬레이터를 켤 때 불러오는 공용 가짜 데이터와 그 안내(진짜 Firebase에 넣는 법 포함) |

> 진짜 Firebase에 보안 규칙 · 색인 올리기와 시연 기기에 APK로 설치하기는 [SETUP.md](./SETUP.md#3-진짜-firebase로-맞춰-보기--시연)에 정리했습니다.

## 📁 폴더 구조

```
WalkLog/
├── android/                 # Android Studio 프로젝트 (이 폴더를 Android Studio로 열기)
│   ├── app/
│   ├── gradle/
│   ├── build.gradle.kts
│   └── settings.gradle.kts
├── firebase/                # 백엔드 설정 · 보안 규칙 · 에뮬레이터 가짜 데이터
├── .github/                 # 이슈 · PR 템플릿, 라벨러, README 그림(assets/)
├── .coderabbit.yaml         # CodeRabbit 리뷰 설정
├── AGENTS.md                # AI 작업 규칙
├── CLAUDE.md                # Claude Code용 (AGENTS.md를 불러옴)
├── CONVENTION.md            # 협업 컨벤션
├── README.md
└── SETUP.md                 # 개발 환경 세팅 안내
```

### 앱 패키지 구조 (`android/app/src/main/java/.../walklog/`)

새 코드는 아래 폴더 중 맞는 곳에 둡니다(PR 라벨러가 경로를 봅니다).

```
walklog/
├── feature/
│   ├── auth/        # 시작 · 로그인 · 회원가입, 약관, 온보딩(프로필 · 권한)
│   ├── record/      # 오늘의 로그(기록 시작 · 멈추기), 로그 남기기 · 수정
│   ├── photomap/    # 지도 탭, 기록 중 지도, 따라 걷기
│   ├── discover/    # 탐색 · 검색, 로그 상세(detail/)
│   └── mypage/      # 홈, 내 로그, 보관함, 프로필, 설정
├── data/            # 외부 서비스 접근 (Repository), 구현 연결은 AppContainer.kt
├── domain/          # GPS 필터링, 거리 · 구간 계산, 사진 ↔ 경로 매칭, 코스 빌더, 따라 걷기 진행
└── ui/
    ├── theme/       # 디자인 토큰(색 · 글꼴 · 간격 · 모양)과 앱 테마
    ├── components/  # 공통 Compose 컴포넌트
    └── navigation/  # 화면 주소(WalkLogRoutes) · 화면 이동(NavHost)
```

## ▶️ 시작하기

처음 세팅은 [SETUP.md](./SETUP.md)를 위에서부터 따라 하세요. Android Studio로는 `android/` 폴더를 엽니다.

## 📚 문서

| 문서 | 내용 |
| ---- | ---- |
| [Setup](./SETUP.md) | 처음 세팅, 개발할 때마다 할 일, 진짜 Firebase로 시연하기(규칙 · 색인 올리기, APK 설치), 자주 막히는 문제를 정리했습니다. |
| [가짜 데이터](./firebase/SEED.md) | 에뮬레이터 가짜 데이터 내용, 시험용 계정, 다시 만드는 법, 진짜 Firebase에 넣는 법을 정리했습니다. |
| [Convention](./CONVENTION.md) | 커밋 · 브랜치 · 네이밍 컨벤션과 라벨링 필수 규칙을 정리했습니다. |

## 👥 역할

| 이름 | 담당 |
| --- | --- |
| 안재인 | 로그인 · 사용자 인증, 탐색 피드 · 검색 · 테마, 디자인 시스템 |
| 황대경 | 홈 · 프로필 · 설정, 계정 관리, 데모 영상 |
| 인지환 | 사진 지도 · 경로 핀, GPS 산책 기록, 실기기 테스트 |
