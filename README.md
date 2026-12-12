# kanavi Android 재구축

발표 APK와 대화에 남은 기능을 기준으로 만든 Kotlin·Compose 프로젝트다. 프로젝트, 바탕화면, 문서, Codex 작업 트리와 이전에 조사한 사용자 폴더 Git 저장소에서 원래 kanavi 커밋을 찾지 못했다. 이 저장소의 커밋 날짜와 변경 내용은 실제 재구축 작업을 기록한다.

## 로컬 실행

Python 3.11 이상, JDK 21, Gradle 8.14.2, Android SDK 36을 준비한다. 아래 명령은 이 폴더에서 실행한다.

```powershell
python extract_assets.py ../kanavi-final.apk
gradle :app:testDebugUnitTest :app:assembleDebug
```

콘텐츠 추출은 발표 APK 해시를 검사한다. 사진과 한국어 발음은 저장소에서 제외했으며 APK를 보관한 환경에서 다시 추출할 수 있다. 앱 ID `app.kanavi.recovered`로 발표 APK와 함께 설치할 수 있다.

## 구현·검증 범위

- APK에서 사진과 발음 각 110개, 11일치 카드 구성 및 5개 언어의 콘텐츠 연결을 확인했다.
- 쉬움 스와이프, 보통 3지선다, 어려움 직접 입력, 정답 자동 진행과 오답 해설, 외부 사진 검색, Typecast 발음, 순서 섞기 및 일차별 초기화를 재구현했다.
- 로컬 저장은 SharedPreferences를 사용한다. 기존 Room DB 업그레이드와 기록 호환은 별도 작업이다.
- 해설과 정답은 APK의 5개 언어 데이터를 읽는다. 화면 기본 문구는 영어다. 인트로는 까치 몸통 이미지의 등장 동작을 구현했다. 원본의 날개·주머니 모션, 카드 스택 및 화면 배치 일치 여부는 후속 비교 항목이다.
- 실기기에서 앱과 기준 APK를 나란히 실행해 화면, 음성, 뒤로가기, 초기화, 이어하기를 비교해야 한다.

제출용 그래프는 `git log --graph --oneline --decorate --all`로 생성한다. 대표 변경의 실제 해시와 diff를 확인한 뒤 제출 설명에 추가한다.
