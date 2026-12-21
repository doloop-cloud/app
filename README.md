# app

petclinic 애플리케이션 소스. `web`(프론트) · `was`(API) 두 이미지를 만든다.

## 1. 구조

```text
app/
├── .github/
│   ├── CODEOWNERS
│   └── workflows/
│       └── app.build.yml      빌드 검증 · ECR/ACR push · k8s 이미지 태그 갱신
├── web/                       web 소스 + Dockerfile
└── was/                       was 소스 + Dockerfile
```

앱을 추가하면 `{앱}/Dockerfile`, `app.build.yml` 의 `matrix.app`, infra `shared` 의 저장소 목록, k8s `apps/petclinic` 차트(values · 템플릿의 앱 목록)에 같은 이름을 넣는다.

## 2. 파이프라인

```text
feat/<작업> ──push──▶ dev ──PR──▶ main ──병합──▶ 빌드 1번 ─┬─▶ ECR (서울)  <IMAGE_PREFIX>-web:<digest7>
   빌드 검증            빌드 검증   빌드 검증                 └─▶ ACR (한국)  <IMAGE_PREFIX>-web:<digest7>
                                   (누구나 병합)                        │
                                                                        ▼
                                         manifest (앱마다) ─┬─▶ k8s main 으로 태그 변경 PR (deploy/<앱>-<digest7>)
                                                            │      사람이 diff 확인 · 병합 → Argo CD 가 prod 배포
                                                            └─▶ k8s dev 에 태그 커밋 → Argo CD 가 dev(petclinic-dev) 배포
```

| 이벤트 | 하는 일 | 자격 증명 |
|---|---|---|
| `feat/**` · `dev` push, PR(→dev, →main) | `docker build` 만 (push 없음) | 없음 |
| main push(병합) · 수동 | 빌드 → ECR · ACR push (수동 실행은 여기까지) | environment `release` |
| main push(병합) | 앱마다 k8s main 으로 태그 변경 PR, k8s dev 에 태그 커밋 (manifest) | GitHub App 토큰 |

- 태그는 **이미지 digest 앞 7자리**다(`sha256:f6a40a5…` → `f6a40a5`). 빌드가 재현 가능해서 소스가 같으면 digest · 태그가 같다. 레지스트리에 그 태그가 이미 있으면 push 하지 않고, k8s 태그도 그대로라 배포가 생기지 않는다. 어느 커밋에서 빌드했는지는 k8s PR 본문의 source 링크로 찾는다.
- 재현 가능한 빌드를 위해 지키는 것
  - 이미지 라벨에 빌드마다 바뀌는 값(created · revision · version)을 넣지 않는다 (source · title 만)
  - `SOURCE_DATE_EPOCH=315532802`(1980-01-01) 상수로 이미지 생성 시각 · 레이어 파일 시각(`rewrite-timestamp`) · was jar 안 파일 시각(`project.build.outputTimestamp`)을 고정한다
  - Dockerfile 의 베이스 이미지는 digest 로 고정한다(`httpd:2.4@sha256:…`). 베이스를 올리면 새 이미지라 새로 배포된다
  - CI 는 빌드 → digest 확인 → 없는 레지스트리에만 push → push 한 digest 가 처음과 같은지 검증한다. 다르면 실패한다
- 바뀐 앱만 빌드한다. `web/` 이 바뀌면 web 만, `was/` 가 바뀌면 was 만 빌드 · push · PR 한다(빌드 시간 절약). `app.build.yml` 만 바뀌면 PR · dev 에서는 모든 앱을 빌드해 검증하고, main 에서는 빌드하지 않는다. 수동 실행은 모든 앱을 빌드 · push 한다
- ECR · ACR 저장소는 IMMUTABLE 이라 같은 태그를 덮어쓸 수 없다.
- 이미지는 한 번 빌드해서 두 레지스트리에 같은 다이제스트로 올린다. Azure(AKS)와 AWS(EKS)가 같은 이미지를 실행한다.
- 배포도 PR 을 거친다. 봇이 앱마다 k8s 저장소 **main** 으로 태그 변경 PR 을 열고, 그 PR 을 병합하는 것이 prod 배포 승인이다. 되돌릴 때는 그 PR 을 revert 한다.
- dev 사이트(`values-azure-dev.yaml`, k8s dev 브랜치를 따라감)는 PR 없이 dev 에 바로 커밋되어 먼저 배포된다.

## 3. GitHub 설정

| 종류 | 이름 | 값 |
|---|---|---|
| Variable | `AWS_REGION` | `ap-northeast-2` (ECR 리전, 서울) |
| Variable | `AZURE_TENANT_ID` · `AZURE_SUBSCRIPTION_ID` | |
| Variable | `ACR_NAME` | ACR 이름(`<ACR_NAME>.azurecr.io`) |
| Variable | `IMAGE_PREFIX` | `petclinic` → 저장소 `petclinic-web` · `petclinic-was` |
| Variable | `K8S_BOT_APP_ID` | k8s 저장소에 설치한 GitHub App ID (권한: Contents · Pull requests 읽기/쓰기). 비워두면 manifest 를 건너뛴다 |
| Secret | `K8S_BOT_PRIVATE_KEY` | 위 GitHub App 의 private key |
| Environment `release` (배포 브랜치 `main` 만) | `AWS_ROLE_ARN` · `AZURE_CLIENT_ID` | infra global 이 만든 이미지 push 용 역할 · 관리 ID |

Ruleset (infra 와 같은 구조):

| 브랜치 | 규칙 |
|---|---|
| `main` | PR 필수 · 승인 없음(팀원 누구나 병합) · 필수 체크(`build (web)`, `build (was)`) · force push · 삭제 금지 |
| `dev` | force push · 삭제 금지 (바로 push 가능) |

## 4. 작업 흐름 (팀원용)

```bash
git fetch origin
git switch -c feat/<작업> origin/dev
# 작업 · 커밋
git fetch origin
git rebase origin/dev
git push origin HEAD:dev
```

1. GitHub 에서 **base: `main` ← compare: `dev`** 로 PR 을 연다 (`gh pr create --base main --head dev`). 이미 열려 있으면 커밋이 자동으로 붙는다
2. `build (web)` · `build (was)` 가 성공하면 **Merge** 한다 → 이미지가 ECR · ACR 에 push 된다

- `git push origin HEAD:dev` 는 지금 브랜치를 원격 dev 로 올린다. 로컬 브랜치 이름과 달라 콜론이 필요하다. 콜론이 싫으면 로컬 `dev` 에서 작업하고 `git push origin dev`
- push 가 `rejected (non-fast-forward)` 로 거절되면 `git fetch origin && git rebase origin/dev` 후 다시 push 한다. dev · main 은 force push 가 막혀 있다
- 미리 빌드를 확인하고 싶으면 작업 브랜치를 push 하고 `feat → dev` PR 을 열어도 된다(필수 아님)
