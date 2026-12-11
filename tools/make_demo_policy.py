#!/usr/bin/env python3
"""Generates the SYNTHETIC demo fixture policy. Every variable is fictional (Greek-letter markers,
'Sigma Zone'); weights/threshold are deliberately unrelated to any historical candidate numbers.
This is NOT clinical content and is never activatable for clinical mode (kind=DEMO_FICTIONAL)."""
import json
def L(ar, en): return {"ar": ar, "en": en}
YNU = ["yes", "no", "unknown"]
def ans(q, *c): return {"op": "answer", "q": q, "anyOf": list(c)}
def all_(*p): return {"op": "all", "of": list(p)}
F = "(خيالي)"
payload = {
 "schemaVersion": 1, "policyId": "DEMO-FICTIONAL-01", "version": "0.6.0", "kind": "DEMO_FICTIONAL",
 "title": L("سياسة تدريبية خيالية — للعرض فقط", "Fictional training policy — demonstration only"),
 "issuer": "V-TRIAGE design team (synthetic fixture)", "facility": "None — synthetic",
 "ageBands": [
   {"id": "demo_child", "label": L("طفل — نطاق تجريبي", "Child — demo band")},
   {"id": "demo_adult", "label": L("بالغ — نطاق تجريبي", "Adult — demo band")}],
 "questions": [
   {"id": "A1", "section": "AGE", "glyph": "age", "responses": ["demo_child", "demo_adult", "unknown"],
    "text": L("ما الفئة العمرية للحالة التدريبية؟", "Which age band applies to the training case?"),
    "help": L("النطاقات هنا تجريبية بلا حدود رقمية؛ الحد الحقيقي يأتي من السياسة المعتمدة فقط.", "Bands are demo-only with no numeric boundary; real boundaries come only from an approved policy.")},
   {"id": "R1", "section": "RED_FLAG", "glyph": "alert", "responses": YNU,
    "text": L("هل تظهر علامة الخطر التدريبية «دلتا الحمراء»؟", "Is the fictional red-flag marker “Red Delta” present?")},
   {"id": "E1", "section": "EXPOSURE", "glyph": "route", "responses": YNU,
    "text": L("هل زارت الحالة التدريبية «منطقة سيغما» الخيالية؟", "Did the training case visit the fictional “Sigma Zone”?")},
   {"id": "E2", "section": "EXPOSURE", "glyph": "person", "responses": YNU, "appliesWhen": ans("E1", "yes"),
    "text": L("هل خالطت حالةً خيالية موسومة «سيغما»؟", "Contact with a fictional “Sigma”-tagged case?")},
   {"id": "S1", "section": "SYMPTOM", "glyph": "wind", "responses": YNU,
    "text": L("هل العلامة التدريبية «أوميغا» موجودة؟", "Is the fictional sign “Omega” present?")},
   {"id": "S2", "section": "SYMPTOM", "glyph": "node", "responses": YNU,
    "text": L("هل العلامة التدريبية «كابا» موجودة؟", "Is the fictional sign “Kappa” present?")},
   {"id": "S4", "section": "SYMPTOM", "glyph": "node", "responses": YNU,
    "text": L("هل العلامة التدريبية «زيتا» موجودة؟", "Is the fictional sign “Zeta” present?"),
    "help": L("«كابا» و«زيتا» مجموعة واحدة تُحتسب مرة واحدة فقط.", "“Kappa” and “Zeta” form one group, counted once.")},
   {"id": "S3", "section": "SYMPTOM", "glyph": "minor_trauma", "responses": YNU,
    "text": L("هل المتغير التدريبي «لامدا» (إصابة سطحية خيالية) موجود؟", "Is the fictional variable “Lambda” (superficial-injury marker) present?")},
   {"id": "C1", "section": "SYMPTOM", "glyph": "shield", "responses": YNU, "appliesWhen": ans("A1", "demo_adult"),
    "text": L("هل المتغير المزمن التدريبي «ثيتا» موجود؟", "Is the fictional chronic variable “Theta” present?")}],
 "rules": {
   "scoring": {"label": L("مؤشر تدريبي خيالي", "Fictional training index"), "threshold": 6,
     "groups": [{"id": "g_exp", "weight": 2, "label": L("مجموعة التعرض الخيالية", "Fictional exposure group")},
                {"id": "g_kz", "weight": 2, "label": L("مجموعة كابا/زيتا", "Kappa/Zeta group")}],
     "items": [{"id": "x_e1", "questionId": "E1", "group": "g_exp"}, {"id": "x_e2", "questionId": "E2", "group": "g_exp"},
               {"id": "x_s1", "questionId": "S1", "weight": 5}, {"id": "x_s2", "questionId": "S2", "group": "g_kz"},
               {"id": "x_s4", "questionId": "S4", "group": "g_kz"}, {"id": "x_c1", "questionId": "C1", "weight": 1}]},
   "urgent": [{"id": "u_red", "when": ans("R1", "yes"), "label": L("علامة خطر تدريبية", "Fictional red-flag marker")}],
   "precautions": [{"id": "pr_alpha", "when": {"op": "scoreAtLeast", "value": 6}, "precautions": ["pc_alpha"]},
                   {"id": "pr_beta", "when": ans("E2", "yes"), "precautions": ["pc_beta"]}],
   "destinations": [
     {"id": "d_crit", "when": ans("R1", "yes"), "route": "critical"},
     {"id": "d_iso", "when": ans("E2", "yes"), "route": "isolation"},
     {"id": "d_resp", "when": {"op": "scoreAtLeast", "value": 6}, "route": "respiratory"},
     {"id": "d_trauma", "when": ans("S3", "yes"), "route": "minor_trauma"},
     {"id": "d_fast", "when": all_(ans("S2", "yes"), ans("S1", "no")), "route": "fast_track"},
     {"id": "d_gen", "when": all_(ans("R1", "no"), ans("S1", "no"), ans("S2", "no"), ans("S4", "no"), ans("S3", "no")), "route": "general"}],
   "incompleteGuidance": L("التقييم غير مكتمل: لا توجد وجهة. اتبع الإجراء المعتمد في المنشأة.", "Assessment incomplete: no destination. Follow the facility's approved process.")},
 "precautionDefs": [
   {"id": "pc_alpha", "label": L("مجموعة احتياطات «ألفا» (خيالية)", "Precaution set “Alpha” (fictional)"), "ppe": ["ppe_face", "ppe_resp", "ppe_hands"]},
   {"id": "pc_beta", "label": L("مجموعة احتياطات «بيتا» (خيالية)", "Precaution set “Beta” (fictional)"), "ppe": ["ppe_head", "ppe_face", "ppe_resp", "ppe_body", "ppe_hands"]}],
 "ppe": [
   {"id": "ppe_head", "zone": "HEAD", "label": L("الرأس — عنصر تدريبي", "Head — training item"), "detail": L("مثال توضيحي غير معتمد. المحتوى الحقيقي من سياسة مكافحة العدوى المعتمدة.", "Illustrative, not approved. Real content comes from the approved infection-control policy.")},
   {"id": "ppe_face", "zone": "EYES_FACE", "label": L("العين والوجه — عنصر تدريبي", "Eyes & face — training item"), "detail": L("مثال توضيحي غير معتمد.", "Illustrative, not approved.")},
   {"id": "ppe_resp", "zone": "RESPIRATORY", "label": L("الجهاز التنفسي — عنصر تدريبي", "Respiratory — training item"), "detail": L("مثال توضيحي غير معتمد.", "Illustrative, not approved.")},
   {"id": "ppe_body", "zone": "BODY", "label": L("الجسم — عنصر تدريبي", "Body — training item"), "detail": L("مثال توضيحي غير معتمد.", "Illustrative, not approved.")},
   {"id": "ppe_hands", "zone": "HANDS", "label": L("اليدان — عنصر تدريبي", "Hands — training item"), "detail": L("مثال توضيحي غير معتمد.", "Illustrative, not approved.")}],
 "patientMessages": [
   {"route": r, "text": L("نص تدريبي غير معتمد: يرجى اتباع توجيهات الطاقم إلى منطقة الانتظار المحددة لك.", "Training text, not approved: please follow staff directions to your assigned waiting area.")}
   for r in ["general", "respiratory", "isolation", "fast_track", "critical", "minor_trauma"]],
 "emergency": {"title": L("اتبع إجراء الطوارئ المعتمد في المنشأة", "Follow the facility's approved emergency procedure"),
   "steps": [L("استدعِ فريق الطوارئ وفق الإجراء المحلي المعتمد.", "Call the emergency team per the approved local procedure."),
             L("لا تنتظر إكمال الأسئلة أو أي نتيجة من هذا الجهاز.", "Do not wait for questions or any result from this device."),
             L("هذا الجهاز لا يغني عن التقييم السريري أو الرعاية الطارئة.", "This device does not replace clinical assessment or emergency care.")]},
 "expectedCases": [
   {"id": "c1_general", "complete": True, "urgent": "NONE_IDENTIFIED", "destination": "general", "score": 0,
    "answers": {"A1": "demo_adult", "R1": "no", "E1": "no", "S1": "no", "S2": "no", "S4": "no", "S3": "no", "C1": "no"}},
   {"id": "c2_resp", "complete": True, "urgent": "NONE_IDENTIFIED", "destination": "respiratory", "score": 9,
    "answers": {"A1": "demo_adult", "R1": "no", "E1": "yes", "E2": "no", "S1": "yes", "S2": "no", "S4": "yes", "S3": "no", "C1": "no"}},
   {"id": "c3_critical", "complete": True, "urgent": "ESCALATE", "destination": "critical", "score": 0,
    "answers": {"A1": "demo_adult", "R1": "yes", "E1": "no", "S1": "no", "S2": "no", "S4": "no", "S3": "no", "C1": "no"}},
   {"id": "c4_unknown_flag", "complete": False, "urgent": "INDETERMINATE", "destination": None, "score": 0,
    "answers": {"A1": "demo_adult", "R1": "unknown", "E1": "no", "S1": "no", "S2": "no", "S4": "no", "S3": "no", "C1": "no"}},
   {"id": "c5_isolation", "complete": True, "urgent": "NONE_IDENTIFIED", "destination": "isolation", "score": 2,
    "answers": {"A1": "demo_child", "R1": "no", "E1": "yes", "E2": "yes", "S1": "no", "S2": "no", "S4": "no", "S3": "no"}},
   {"id": "c6_trauma", "complete": True, "urgent": "NONE_IDENTIFIED", "destination": "minor_trauma", "score": 0,
    "answers": {"A1": "demo_adult", "R1": "no", "E1": "no", "S1": "no", "S2": "no", "S4": "no", "S3": "yes", "C1": "no"}},
   {"id": "c7_fast", "complete": True, "urgent": "NONE_IDENTIFIED", "destination": "fast_track", "score": 2,
    "answers": {"A1": "demo_adult", "R1": "no", "E1": "no", "S1": "no", "S2": "yes", "S4": "no", "S3": "no", "C1": "no"}},
   {"id": "c8_incomplete", "complete": False, "urgent": "NONE_IDENTIFIED", "destination": None, "score": None,
    "answers": {"A1": "demo_adult", "R1": "no", "E1": "no", "S1": "unknown", "S2": "no", "S4": "no", "S3": "no", "C1": "no"}}]
}
for c in payload["expectedCases"]:
    if c["destination"] is None: del c["destination"]
    if c["score"] is None: del c["score"]
json.dump({"payload": payload}, open("app/src/main/assets/policy/demo-fictional-policy.json", "w"), ensure_ascii=False, indent=1)
print("ok")
