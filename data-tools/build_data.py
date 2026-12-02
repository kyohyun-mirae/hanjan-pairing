#!/usr/bin/env python3
"""
한잔페어링 기준 데이터 만들기
  - drinks.json : 술 종류(types) + 전통주 제품(products)
  - foods.json  : 안주 목록 (대표식품 기준으로 묶은 것)

사용법 (공공데이터포털에서 받은 CSV를 그대로 넣으면 됨, 인코딩은 자동 판별)
  python3 build_data.py --sool 전통주정보.csv --food 음식표준데이터.csv --out .

입력
  --sool : 한국농수산식품유통공사_전통주정보 (https://www.data.go.kr/data/15048755/fileData.do)
  --food : 전국통합식품영양성분정보(음식)표준데이터 (https://www.data.go.kr/data/15100070/standard.do)
"""
import argparse
import csv
import io
import json
import re
import statistics
from collections import Counter, defaultdict
from datetime import date

# ---------------------------------------------------------------------------
# 공통
# ---------------------------------------------------------------------------

def read_csv(path):
    raw = open(path, "rb").read()
    for enc in ("utf-8-sig", "cp949"):
        try:
            text = raw.decode(enc)
            break
        except UnicodeDecodeError:
            continue
    else:
        raise SystemExit(f"{path}: 인코딩을 알 수 없어요 (UTF-8, CP949 둘 다 아님)")
    return list(csv.DictReader(io.StringIO(text)))


def clean(s):
    """앞뒤 공백 제거, 연속 공백 하나로"""
    return re.sub(r"\s+", " ", (s or "").strip())


def num(s):
    s = (s or "").strip()
    if not s:
        return None
    try:
        v = float(s)
    except ValueError:
        return None
    return int(v) if v.is_integer() else round(v, 2)


# ---------------------------------------------------------------------------
# 술
# ---------------------------------------------------------------------------

# 화면 대분류. legalTypes는 주세법(국세청) 주종
DRINK_CATEGORIES = [
    {"id": "soju", "name": "소주", "legalTypes": ["소주"]},
    {"id": "beer", "name": "맥주", "legalTypes": ["맥주"]},
    {"id": "traditional", "name": "전통주", "legalTypes": ["탁주", "약주", "청주", "과실주", "일반증류주", "리큐르"]},
    {"id": "wine", "name": "와인", "legalTypes": ["과실주"]},
    {"id": "spirits", "name": "양주", "legalTypes": ["위스키", "브랜디", "일반증류주"]},
    {"id": "etc", "name": "기타", "legalTypes": ["청주", "리큐르", "일반증류주", "기타주류"]},
]

# 술 종류. abvRange가 GENERAL인 것은 일반적인 범위를 직접 정리한 값 (검토 필요),
# DATA인 것은 전통주정보의 제품 도수로 계산한 값.
# tags는 페어링용 맛 태그 초안 (검토 필요)
DRINK_TYPES = [
    # 소주
    {"id": "soju", "name": "소주", "category": "soju", "legalType": "소주",
     "aliases": ["희석식 소주", "참이슬", "처음처럼", "진로", "새로", "좋은데이", "대선", "한라산", "잎새주"],
     "abvRange": [16, 21], "tags": ["깔끔함", "쌉쌀함"], "description": "주정을 물로 희석해 만든 대중 소주예요."},
    {"id": "distilled-soju", "name": "증류식 소주", "category": "soju", "legalType": "소주",
     "aliases": ["전통 소주", "안동소주"], "tags": ["곡물향", "묵직함"],
     "description": "쌀 같은 곡물로 빚은 술을 증류한 소주예요."},
    # 맥주
    {"id": "lager", "name": "라거", "category": "beer", "legalType": "맥주",
     "aliases": ["카스", "테라", "하이트", "켈리", "클라우드"],
     "abvRange": [4, 5.5], "tags": ["탄산", "청량함", "쌉쌀함"], "description": "가장 흔한 맑고 시원한 맥주예요."},
    {"id": "ale", "name": "에일", "category": "beer", "legalType": "맥주", "aliases": ["페일 에일"],
     "abvRange": [4.5, 7], "tags": ["탄산", "과일향"], "description": "상면발효로 향이 풍부한 맥주예요."},
    {"id": "ipa", "name": "IPA", "category": "beer", "legalType": "맥주", "aliases": ["인디아 페일 에일"],
     "abvRange": [5.5, 7.5], "tags": ["탄산", "쓴맛", "홉향"], "description": "홉을 많이 넣어 쓴맛과 향이 강한 에일이에요."},
    {"id": "stout", "name": "흑맥주", "category": "beer", "legalType": "맥주", "aliases": ["스타우트", "포터"],
     "abvRange": [4, 8], "tags": ["탄산", "로스팅향", "묵직함"], "description": "볶은 맥아로 진한 색과 커피 같은 맛을 낸 맥주예요."},
    {"id": "wheat-beer", "name": "밀맥주", "category": "beer", "legalType": "맥주", "aliases": ["바이젠", "윗비어"],
     "abvRange": [4, 5.5], "tags": ["탄산", "부드러움", "과일향"], "description": "밀을 넣어 부드럽고 향긋한 맥주예요."},
    # 전통주 (도수는 전통주정보 데이터로 계산)
    {"id": "makgeolli", "name": "막걸리", "category": "traditional", "legalType": "탁주",
     "aliases": ["탁주"], "tags": ["단맛", "산미", "탄산"], "description": "쌀을 발효해 거르지 않고 빚은 탁한 술이에요."},
    {"id": "dongdongju", "name": "동동주", "category": "traditional", "legalType": "탁주",
     "aliases": [], "tags": ["단맛", "산미"], "description": "밥알이 동동 뜨는 맑은 윗부분을 떠낸 탁주예요."},
    {"id": "yakju", "name": "약주·청주", "category": "traditional", "legalType": "약주",
     "aliases": ["약주", "청주"], "tags": ["단맛", "깔끔함", "곡물향"], "description": "발효한 술을 맑게 걸러낸 술이에요."},
    {"id": "fruit-wine", "name": "과실주", "category": "traditional", "legalType": "과실주",
     "aliases": ["복분자주", "매실주", "오미자주"], "tags": ["단맛", "과일향", "산미"],
     "description": "과일을 발효해 만든 한국 술이에요."},
    {"id": "korean-wine", "name": "한국 와인", "category": "wine", "legalType": "과실주",
     "aliases": [], "tags": ["과일향", "산미"], "description": "국산 포도와 과일로 만든 와인이에요."},
    {"id": "traditional-spirit", "name": "전통 증류주", "category": "traditional", "legalType": "일반증류주",
     "aliases": ["고소리술", "문배술"], "tags": ["묵직함", "곡물향"], "description": "전통 방식으로 증류한 독한 술이에요."},
    {"id": "traditional-liqueur", "name": "전통 리큐르", "category": "traditional", "legalType": "리큐르",
     "aliases": ["담금주"], "tags": ["단맛", "약재향"], "description": "증류주에 과일·약재 등을 더한 술이에요."},
    # 와인
    {"id": "red-wine", "name": "레드 와인", "category": "wine", "legalType": "과실주", "aliases": ["레드"],
     "abvRange": [12, 15], "tags": ["떫은맛", "과일향", "묵직함"], "description": "적포도를 껍질째 발효한 와인이에요."},
    {"id": "white-wine", "name": "화이트 와인", "category": "wine", "legalType": "과실주", "aliases": ["화이트"],
     "abvRange": [11, 13.5], "tags": ["산미", "과일향", "깔끔함"], "description": "청포도나 껍질을 뺀 포도즙으로 만든 와인이에요."},
    {"id": "sparkling-wine", "name": "스파클링 와인", "category": "wine", "legalType": "과실주", "aliases": ["샴페인", "프로세코", "카바"],
     "abvRange": [10.5, 12.5], "tags": ["탄산", "산미", "깔끔함"], "description": "기포가 있는 와인이에요."},
    {"id": "rose-wine", "name": "로제 와인", "category": "wine", "legalType": "과실주", "aliases": ["로제"],
     "abvRange": [11, 13], "tags": ["과일향", "산미"], "description": "분홍빛이 도는 가벼운 와인이에요."},
    # 양주
    {"id": "whisky", "name": "위스키", "category": "spirits", "legalType": "위스키", "aliases": ["스카치", "버번"],
     "abvRange": [40, 46], "tags": ["묵직함", "오크향", "스모키"], "description": "곡물을 증류해 나무통에 숙성한 술이에요."},
    {"id": "vodka", "name": "보드카", "category": "spirits", "legalType": "일반증류주", "aliases": [],
     "abvRange": [37.5, 40], "tags": ["깔끔함", "독함"], "description": "향이 거의 없이 깨끗한 증류주예요."},
    {"id": "gin", "name": "진", "category": "spirits", "legalType": "일반증류주", "aliases": [],
     "abvRange": [37.5, 47], "tags": ["허브향", "깔끔함"], "description": "주니퍼베리 같은 허브 향을 입힌 증류주예요."},
    {"id": "rum", "name": "럼", "category": "spirits", "legalType": "일반증류주", "aliases": [],
     "abvRange": [37.5, 40], "tags": ["단맛", "바닐라향"], "description": "사탕수수로 만든 증류주예요."},
    {"id": "tequila", "name": "데킬라", "category": "spirits", "legalType": "일반증류주", "aliases": [],
     "abvRange": [35, 40], "tags": ["독함", "풀향"], "description": "용설란으로 만든 멕시코 증류주예요."},
    {"id": "brandy", "name": "브랜디", "category": "spirits", "legalType": "브랜디", "aliases": ["코냑"],
     "abvRange": [36, 40], "tags": ["과일향", "묵직함", "단맛"], "description": "포도주를 증류해 숙성한 술이에요."},
    # 기타
    {"id": "sake", "name": "사케", "category": "etc", "legalType": "청주", "aliases": ["니혼슈"],
     "abvRange": [14, 17], "tags": ["깔끔함", "곡물향", "단맛"], "description": "쌀로 빚은 일본식 청주예요."},
    {"id": "highball", "name": "하이볼", "category": "etc", "legalType": None, "aliases": [],
     "abvRange": [5, 9], "tags": ["탄산", "청량함"], "description": "위스키 등에 탄산수를 섞은 술이에요."},
    {"id": "baijiu", "name": "고량주", "category": "etc", "legalType": "일반증류주", "aliases": ["백주", "빼갈"],
     "abvRange": [38, 56], "tags": ["독함", "향이 강함"], "description": "수수로 만든 중국 증류주예요."},
    {"id": "liqueur", "name": "리큐르", "category": "etc", "legalType": "리큐르", "aliases": [],
     "abvRange": [15, 40], "tags": ["단맛", "향이 강함"], "description": "증류주에 과일·허브·설탕을 더한 술이에요."},
]

WINE_WORDS = re.compile(r"와인|wine|레드|화이트|로제|스파클링", re.I)


def legal_type_of(row, issues):
    """전통주정보의 '성분1' → 정리된 주종. 비어 있으면 이름·소개로 추정"""
    raw = clean(row["성분1"])
    if raw:
        return raw, False
    name, intro = row["제품명"], row["제품소개"]
    if "막걸리" in name or "탁주" in intro or "막걸리" in intro:
        guess = "탁주(고도)"
    elif WINE_WORDS.search(name):
        guess = "과실주"
    elif "소주" in name:
        guess = "증류주"
    else:
        guess = ""
    issues.append({"product": clean(name), "issue": f"주종이 비어 있어 '{guess or '알 수 없음'}'으로 추정"})
    return guess, True


def type_of(name, legal):
    if legal.startswith("탁주"):
        return "dongdongju" if "동동주" in name else "makgeolli"
    if legal == "약주":
        return "yakju"
    if legal == "과실주":
        return "korean-wine" if WINE_WORDS.search(name) else "fruit-wine"
    if legal == "증류주":
        return "distilled-soju" if "소주" in name else "traditional-spirit"
    if legal == "리큐르":
        return "traditional-liqueur"
    return None


def build_drinks(rows):
    issues = []
    products = []
    seen = {}
    for row in rows:
        name = clean(row["제품명"])
        if not name:
            continue
        legal, inferred = legal_type_of(row, issues)
        type_id = type_of(name, legal)
        if not type_id:
            issues.append({"product": name, "issue": "주종을 알 수 없어 제외"})
            continue

        abv = [num(row[k]) for k in ("알콜도수1", "알콜도수2", "알콜도수3")]
        fixed = []
        for v in abv:
            if v is None:
                continue
            if 0 < v < 1:   # 0.12처럼 단위가 잘못 들어간 값 → 12
                new = round(v * 100, 2)
                new = int(new) if float(new).is_integer() else new
                issues.append({"product": name, "issue": f"도수 {v} → {new}로 고침"})
                v = new
            fixed.append(v)
        volumes = [v for v in (num(row[k]) for k in ("용량1", "용량2", "용량3")) if v]

        brewery = {"name": clean(row["양조장"]) or None,
                   "address": clean(row["양조장주소"]) or None,
                   "homepage": clean(row["홈페이지주소"]) or None}

        # 이름·도수·용량이 같은 중복 행은 하나로 합침 (빈 양조장 정보는 채움)
        key = (name.replace(" ", ""), tuple(fixed), tuple(volumes))
        if key in seen:
            prev = seen[key]
            for k, v in brewery.items():
                if v and not prev["brewery"][k]:
                    prev["brewery"][k] = v
            continue

        legal_types = ["청주" if "청주" in clean(row["성분2"]) else None]
        product = {
            "id": None,
            "name": name,
            "displayName": name,
            "typeId": type_id,
            "legalType": legal.replace("(고도)", "").replace("(저도)", "") if legal.startswith("탁주") else legal,
            "legalTypeRaw": legal + (" (추정)" if inferred else ""),
            "abv": fixed,
            "volumeMl": volumes,
            "description": clean(row["제품소개"]) or None,
            "features": clean(row["특징"]) or None,
            "notes": clean(row["특이사항"]) or None,
            "awards": clean(row["수상내역"]) or None,
            "brewery": brewery,
        }
        if legal_types[0]:
            product["legalTypeAlso"] = legal_types[0]
        seen[key] = product
        products.append(product)

    # 같은 이름이 남아 있으면(도수나 용량이 다른 별개 제품) 화면용 이름에 도수를 붙임
    by_name = defaultdict(list)
    for p in products:
        by_name[p["name"]].append(p)
    for same in by_name.values():
        if len(same) > 1:
            for p in same:
                suffix = f"{p['abv'][0]}도" if p["abv"] else ""
                if p["volumeMl"] and sum(1 for q in same if q["abv"][:1] == p["abv"][:1]) > 1:
                    suffix = (suffix + " " if suffix else "") + f"{p['volumeMl'][0]}ml"
                p["displayName"] = f"{p['name']} ({suffix})" if suffix else p["name"]

    products.sort(key=lambda p: (p["typeId"], p["name"]))
    for i, p in enumerate(products, 1):
        p["id"] = f"tw-{i:04d}"

    # 종류별 제품 수 / 데이터 기반 도수 범위
    types = []
    for t in DRINK_TYPES:
        t = dict(t)
        mine = [p for p in products if p["typeId"] == t["id"]]
        t["productCount"] = len(mine)
        if "abvRange" in t:
            t["abvSource"] = "GENERAL"
        else:
            vals = sorted(v for p in mine for v in p["abv"])
            if vals:
                # 아주 드문 극단값에 끌려가지 않게 5%~95% 구간을 범위로
                lo = vals[int(len(vals) * 0.05)]
                hi = vals[min(len(vals) - 1, int(len(vals) * 0.95))]
                t["abvRange"] = [lo, hi]
                t["abvMedian"] = statistics.median(vals)
            t["abvSource"] = "DATA"
        types.append(t)

    meta = {
        "name": "한잔페어링 술 데이터",
        "version": date.today().isoformat(),
        "counts": {"categories": len(DRINK_CATEGORIES), "types": len(types), "products": len(products)},
        "sources": [
            {"name": "한국농수산식품유통공사_전통주정보", "url": "https://www.data.go.kr/data/15048755/fileData.do",
             "license": "공공데이터포털 이용허락범위 제한 없음", "usedFor": "전통주 제품(products), 전통주 종류의 도수 범위"},
            {"name": "주세법 주종 분류 (국세청)", "url": "https://www.index.go.kr/unify/idx-info.do?idxCd=2465",
             "usedFor": "categories.legalTypes, types.legalType"},
        ],
        "notes": [
            "페어링 추천은 types(술 종류) 기준. products는 전통주 상세 정보용",
            "abvSource가 GENERAL인 도수 범위와 모든 tags는 직접 정리한 초안이라 검토가 필요해요",
            "aliases는 검색용 별칭 (예: 참이슬 → 소주)",
        ],
        "dataIssues": issues,
    }
    return {"meta": meta, "categories": DRINK_CATEGORIES, "types": types, "products": products}


# ---------------------------------------------------------------------------
# 안주
# ---------------------------------------------------------------------------

# 식약처 식품대분류 → 안주 분류. mode: all(전부) / exclude(목록 빼고 전부) / include(목록만)
# 목록 항목은 대표식품명의 일부 문자열
FOOD_RULES = {
    "구이류": ("구이", "all", []),
    "튀김류": ("튀김", "all", []),
    "전·적 및 부침류": ("전·부침", "exclude", ["스크램블드에그", "오믈렛", "달걀부침", "달걀후라이"]),
    "볶음류": ("볶음", "exclude", ["멸치", "감자볶음", "미역줄기", "마늘쫑", "꽈리고추", "건새우", "버섯", "우엉", "파래",
                               "양파볶음", "죽순", "가지볶음", "피망", "호박", "당근", "브로콜리", "머위", "껍질콩", "풋고추",
                               "김치볶음", "고추장볶음", "콩나물잡채", "어묵잡채", "부추잡채", "버섯 잡채", "피망잡채", "소간"]),
    "찜류": ("찜·수육", "exclude", ["달걀찜", "깻잎찜", "애호박찜", "연두부찜", "두부 달걀찜", "꽈리고추찜", "풋고추찜",
                                 "가지찜", "콩나물찜", "수란", "단호박찜", "고구마", "감자", "옥수수", "꼬막무침"]),
    "찌개 및 전골류": ("찌개·전골", "all", []),
    "국 및 탕류": ("탕", "include", ["탕", "해장국", "순대국", "홍합", "굴국"]),
    "생채·무침류": ("무침·냉채", "include", ["골뱅이", "오징어", "낙지", "회무침", "물회", "굴무침", "묵", "해파리", "양장피",
                                      "쥐포", "북어", "소라", "문어", "홍어", "가오리", "간재미", "새우", "피조개", "밴댕이",
                                      "냉채", "탕평채", "닭가슴살 샐러드", "닭고기 샐러드", "닭튀김 샐러드", "파무침"]),
    "조림류": ("조림", "include", ["닭도리탕", "닭볶음탕", "고등어조림", "갈치조림", "코다리조림", "꽁치조림", "삼치조림",
                                "가자미조림", "동태조림", "도루묵조림", "두부조림"]),
    "면 및 만두류": ("면·만두", "include", ["만두", "라면", "짬뽕", "우동", "월남쌈"]),
    "젓갈류": ("회·해산물", "include", ["명란젓", "오징어젓", "게장"]),
    "수·조·어·육류": ("회·해산물", "include", ["육회", "모듬회", "대구포", "소시지"]),
    "채소, 해조류": ("회·해산물", "include", ["파강회"]),
    "밥류": ("회·해산물", "include", ["초밥"]),
    "빵 및 과자류": ("간식·마른안주", "include", ["피자", "핫도그", "크로켓", "비스킷/쿠키/크래커", "초콜릿"]),
    "유제품류 및 빙과류": ("간식·마른안주", "include", ["치즈"]),
    "곡류, 서류 제품": ("간식·마른안주", "include", ["팝콘"]),
    "과일류": ("간식·마른안주", "include", ["과일"]),
    "두류, 견과 및 종실류": ("간식·마른안주", "include", ["견과"]),
}
# 밥류의 '유부 초밥'은 안주로 보기 어려워 뺌
FOOD_EXCLUDE_ALWAYS = ["유부 초밥", "떡만두국", "만두국", "물냉면", "어묵국물", "무국물", "새우젓국", "치킨무"]

# 원본 분류가 안주 분류와 안 맞는 것은 직접 옮김
FOOD_CATEGORY_OVERRIDE = {"소시지": "간식·마른안주", "쑥전": "전·부침"}

# 평소 부르는 이름으로도 찾을 수 있게 붙이는 별칭 (직접 정리)
FOOD_EXTRA_ALIASES = {
    "닭튀김": ["치킨", "후라이드치킨"], "어묵국": ["오뎅탕"], "어묵탕": ["오뎅탕"], "수육": ["보쌈"],
    "모듬회": ["회"], "감자튀김": ["프렌치프라이"], "견과": ["견과류", "땅콩"], "닭볶음": ["닭갈비"],
    "돼지고기볶음": ["제육볶음"], "해물파전": ["파전"], "닭발구이": ["닭발"], "돼지껍데기구이": ["껍데기"],
}

FOOD_CATEGORY_ORDER = ["구이", "튀김", "전·부침", "볶음", "찜·수육", "찌개·전골", "탕", "무침·냉채", "조림",
                       "면·만두", "회·해산물", "간식·마른안주"]

# 영양 정보는 정확도가 높은 출처부터 사용 (같은 대표식품 안에서)
ORIGIN_PRIORITY = ["가정식(분석 함량)", "외식(분석함량)", "외식(재료량 기반 산출함량)",
                   "산업체급식(재료량 기반 산출 함량)", "중고등학교급식(재료량 기반 산출함량)",
                   "초등학교급식(재료량 기반 산출 함량)", "외식(프랜차이즈 등 업체 제공 영양정보)"]

NUTRIENTS = {"kcal": "에너지(kcal)", "protein": "단백질(g)", "fat": "지방(g)",
             "carbohydrate": "탄수화물(g)", "sugar": "당류(g)", "sodium": "나트륨(mg)"}

# 맛 태그 초안 (이름 키워드 기준, 검토 필요)
TAG_RULES = {
    "매운": ["매운", "김치", "낙지", "주꾸미", "쭈꾸미", "떡볶이", "라볶이", "쫄볶이", "고추", "짬뽕", "마라", "제육", "닭볶음",
           "닭갈비", "닭도리탕", "골뱅이", "육개장", "아귀찜", "해물찜", "오징어볶음", "부대찌개", "감자탕", "고추장",
           "순대볶음", "닭발", "불낙", "꽃게탕", "알탕", "해물탕", "깐풍", "라조기", "양념", "코다리", "홍어"],
    "기름진": ["튀김", "까스", "가스", "돈가스", "강정", "탕수", "깐풍", "삼겹", "오겹", "곱창", "막창", "대창", "족발",
            "갈비", "치즈", "피자", "소시지", "베이컨", "햄", "런천미트", "핫도그", "크로켓", "장어", "빈대떡",
            "스테이크", "차돌", "껍데기", "닭다리", "닭날개", "치킨", "멘보샤", "깐쇼"],
    "국물": [],   # 분류로 판단 (탕, 찌개·전골)
    "해산물": ["오징어", "새우", "굴", "홍합", "조개", "바지락", "낙지", "문어", "주꾸미", "게장", "꽃게", "게맛살", "고등어",
            "갈치", "조기", "굴비", "삼치", "연어", "장어", "가자미", "임연수", "동태", "명태", "대구", "아귀", "아구", "코다리",
            "꽁치", "우럭", "광어", "넙치", "도미", "민어", "회", "멸치", "북어", "황태", "전복", "꼬막", "골뱅이", "해물",
            "생선", "참치", "명란", "소라", "홍어", "가오리", "간재미", "피조개", "밴댕이", "해파리", "복어", "복 ", "복지리",
            "키조개", "전어", "청어", "병어", "서대", "옥돔", "양태", "적어", "전갱이", "도다리", "뱅어", "쥐포", "미더덕",
            "도루묵", "알탕", "대합", "재첩", "다슬기", "올갱이", "매생이", "고디", "곰치", "망둥어", "볼락", "숭어", "메기",
            "붕어", "잉어", "송어", "미꾸라지", "추어", "어탕", "몸국", "해신탕", "연포", "양미리", "꼴뚜기", "다시마", "김구이",
            "김튀김", "김부각", "미역튀각"],
    "고기": ["돼지", "소고기", "소갈비", "소등심", "소불고기", "소안심", "소내장", "소곱창", "소사태", "닭", "오리", "삼겹",
           "오겹", "갈비", "불고기", "제육", "족발", "수육", "곱창", "막창", "대창", "스테이크", "베이컨", "햄", "소시지",
           "육회", "떡갈비", "차돌", "갈매기살", "껍데기", "돈가스", "등심", "탕수육", "깐풍기", "라조기", "치킨", "미트",
           "런천미트", "사태", "곰탕", "설렁탕", "도가니", "꼬리", "내장", "순대", "선지", "뼈다귀", "감자탕", "샤브샤브",
           "칠면조", "꿩", "보쌈", "동파육", "난자완스", "완자", "산적", "너비아니", "함박"],
    "달콤한": ["맛탕", "강정", "탕수", "초콜릿", "과일", "비스킷", "쿠키", "팝콘", "데리야끼", "깐쇼", "꿀"],
}


def split_alias(name):
    """'크로켓(고로케)' → ('크로켓', '고로케')"""
    m = re.fullmatch(r"(.+?)\s*\((.+)\)", name)
    return (clean(m.group(1)), clean(m.group(2))) if m else (clean(name), None)


def food_tags(name, category):
    tags = []
    for tag, words in TAG_RULES.items():
        if tag == "국물":
            if category in ("탕", "찌개·전골"):
                tags.append(tag)
            continue
        if any(w in name for w in words):
            tags.append(tag)
    if category in ("튀김", "전·부침") and "기름진" not in tags:
        tags.append("기름진")
    if not any(t in tags for t in ("매운", "기름진", "달콤한")):
        tags.append("담백한")
    return tags


def build_foods(rows):
    groups = defaultdict(list)
    for r in rows:
        rule = FOOD_RULES.get(r["식품대분류명"])
        if not rule:
            continue
        category, mode, words = rule
        rep = clean(r["대표식품명"])
        if any(x in rep for x in FOOD_EXCLUDE_ALWAYS):
            continue
        hit = any(w in rep for w in words)
        if (mode == "include" and not hit) or (mode == "exclude" and hit):
            continue
        groups[(r["대표식품코드"], rep, category, r["식품대분류명"])].append(r)

    foods = {}
    for (code, rep, category, src_cat), items in groups.items():
        # 가장 정확한 출처의 행만 골라서 영양성분 중앙값
        best = min(items, key=lambda x: ORIGIN_PRIORITY.index(x["식품기원명"])
                   if x["식품기원명"] in ORIGIN_PRIORITY else 99)["식품기원명"]
        chosen = [x for x in items if x["식품기원명"] == best]
        nutrition = {}
        for key, col in NUTRIENTS.items():
            vals = [v for v in (num(x[col]) for x in chosen) if v is not None]
            if vals:
                m = statistics.median(vals)
                nutrition[key] = round(m) if key in ("kcal", "sodium") else round(m, 1)
        basis = Counter(x["영양성분함량기준량"] for x in chosen).most_common(1)[0][0]

        primary, alias = split_alias(rep)
        category = FOOD_CATEGORY_OVERRIDE.get(primary, category)
        key = primary.replace(" ", "")
        entry = {
            "id": f"food-{code}",
            "name": primary,
            "aliases": [alias] if alias else [],
            "category": category,
            "sourceCategory": src_cat,
            "code": code,
            "nutrition": {"basis": basis, **nutrition},
            "nutritionSource": {"origin": best, "rows": len(chosen), "totalRows": len(items)},
            "tags": food_tags(rep, category),
        }
        if key in foods:
            # 띄어쓰기만 다른 같은 음식(예: '애호박볶음'/'애호박 볶음')은 행 수가 많은 쪽을 남김
            prev = foods[key]
            keep, drop = (prev, entry) if prev["nutritionSource"]["totalRows"] >= len(items) else (entry, prev)
            keep["aliases"] = sorted(set(keep["aliases"] + drop["aliases"] + [drop["name"]]) - {keep["name"]})
            foods[key] = keep
        else:
            foods[key] = entry

    # '어묵국(어묵탕)'처럼 별칭이 다른 음식 이름과 같으면 합침
    for key in list(foods):
        if key not in foods:
            continue
        f = foods[key]
        for a in list(f["aliases"]):
            akey = a.replace(" ", "")
            if akey in foods and akey != key:
                other = foods.pop(akey)
                f["aliases"] = sorted(set(f["aliases"] + other["aliases"] + [other["name"]]) - {f["name"]})
                f["nutritionSource"]["mergedWith"] = other["id"]

    for f in foods.values():
        extra = FOOD_EXTRA_ALIASES.get(f["name"], [])
        f["aliases"] = sorted(set(f["aliases"] + extra) - {f["name"]})

    result = sorted(foods.values(), key=lambda f: (FOOD_CATEGORY_ORDER.index(f["category"]), f["name"]))
    counts = Counter(f["category"] for f in result)
    meta = {
        "name": "한잔페어링 안주 데이터",
        "version": date.today().isoformat(),
        "counts": {"foods": len(result), "byCategory": {c: counts[c] for c in FOOD_CATEGORY_ORDER}},
        "sources": [
            {"name": "식품의약품안전처_전국통합식품영양성분정보(음식)표준데이터",
             "url": "https://www.data.go.kr/data/15100070/standard.do",
             "usedFor": "안주 이름(대표식품명), 분류, 영양성분"},
        ],
        "notes": [
            "식약처 '대표식품명' 하나가 안주 하나. 같은 대표식품의 여러 메뉴(프랜차이즈 등)는 하나로 묶음",
            "nutrition은 basis(보통 100g)당 값. 같은 대표식품 중 가장 정확한 출처(가정식 분석 > 외식 분석 > 산출 > 프랜차이즈)의 중앙값",
            "1인분 기준량은 원본 데이터에 없어서 넣지 않음",
            "tags는 이름 키워드로 만든 초안이라 검토가 필요해요",
            "aliases 중 치킨·오뎅탕·보쌈 같은 일상 이름은 검색용으로 직접 붙인 것 (FOOD_EXTRA_ALIASES)",
            "밥·죽·나물·김치·장아찌·음료처럼 안주로 보기 어려운 분류는 제외 (FOOD_RULES 참고)",
        ],
        "categories": FOOD_CATEGORY_ORDER,
    }
    return {"meta": meta, "foods": result}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--sool", required=True)
    ap.add_argument("--food", required=True)
    ap.add_argument("--out", default=".")
    a = ap.parse_args()
    drinks = build_drinks(read_csv(a.sool))
    foods = build_foods(read_csv(a.food))
    for name, data in (("drinks.json", drinks), ("foods.json", foods)):
        with open(f"{a.out}/{name}", "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
            f.write("\n")
    print("drinks:", drinks["meta"]["counts"], "issues:", len(drinks["meta"]["dataIssues"]))
    print("foods:", foods["meta"]["counts"])


if __name__ == "__main__":
    main()
