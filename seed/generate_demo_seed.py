#!/usr/bin/env python3
"""
데모 사이트용 시드 데이터 생성기.

    python3 seed/generate_demo_seed.py > seed/demo-seed.sql

schema.sql 을 막 적용한 빈 DB 에 넣는 것을 전제로 PK 를 직접 지정함.
인물·기관·주소·스터디 코드는 모두 가상이고, 질문/답변 문구만 실제 보고서 양식을 참고해 다듬었음.
모든 계정 비밀번호는 "password".
"""
import json
from datetime import date, datetime, timedelta

PASSWORD_HASH = '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi'

# JDBC URL 이 serverTimezone=Asia/Seoul 이고 앱 JVM 은 UTC 라서, DATETIME 은 읽을 때 9시간이 빠져 나감.
# 아래에 적은 시각이 화면에 그대로 보이도록 저장할 때 9시간을 더함
DB_DATETIME_SHIFT = timedelta(hours=9)


def d(s):
    return date.fromisoformat(s) if s else None


def t(s):
    return datetime.fromisoformat(s) if s else None


# ── Users ────────────────────────────────────────────────────────────────────────
# id, name, email, role, job_title
USERS = [
    (1,  'Admin',       'admin@ctms.com', 'ADMIN', 'System Administrator'),
    (2,  'Grace Park',  'pm1@ctms.com',   'PM',    'Project Manager'),
    (3,  'Daniel Cho',  'pm2@ctms.com',   'PM',    'Project Manager'),
    (4,  'Rachel Yoo',  'pm3@ctms.com',   'PM',    'Senior Project Manager'),
    (5,  'Michael Han', 'pm4@ctms.com',   'PM',    'Project Manager'),
    (6,  'Olivia Seo',  'pm5@ctms.com',   'PM',    'Project Director'),
    (7,  'Brian Kwon',  'cra1@ctms.com',  'CRA',   'Senior Clinical Research Associate'),
    (8,  'Emily Jang',  'cra2@ctms.com',  'CRA',   'Clinical Research Associate'),
    (9,  'Kevin Moon',  'cra3@ctms.com',  'CRA',   'Clinical Research Associate'),
    (10, 'Sarah Baek',  'cra4@ctms.com',  'CRA',   'Clinical Research Associate'),
    (11, 'Jason Lim',   'cra5@ctms.com',  'CRA',   'Clinical Research Associate'),
    # IP Monitor(Unblinded) — IPMV 만 씀. portal 자동 매핑으로 ADMIN 이 되는 경우를 그대로 둠
    (12, 'Hannah Choi', 'ipm@ctms.com',   'ADMIN', 'Unblinded Monitor'),
]
USER_NAME = {u[0]: u[1] for u in USERS}
USER_TITLE = {u[1]: u[4] for u in USERS}
ADMIN, GRACE, DANIEL, RACHEL, MICHAEL, OLIVIA = 1, 2, 3, 4, 5, 6
BRIAN, EMILY, KEVIN, SARAH, JASON = 7, 8, 9, 10, 11
HANNAH = 12

# 스터디별 IP Monitor — IPMV 작성자 (역할 무관)
IP_MONITORS = {2: HANNAH}
USERS_CREATED = t('2024-12-02T09:00:00')

# ── Studies ──────────────────────────────────────────────────────────────────────
STUDIES = [
    dict(id=1, protocol_no='ALT-207-P101', project_cd='ALTIP1', drug='ALT-207',
         sponsor='Aurelis Therapeutics, Inc.', population='healthy',
         title='A Phase 1, Randomized, Double-Blind, Placebo-Controlled, Single and Multiple Ascending '
               'Dose Study to Evaluate the Safety, Tolerability, and Pharmacokinetics of ALT-207 '
               'in Healthy Adult Volunteers',
         indication='Idiopathic Pulmonary Fibrosis (IPF)',
         comments='SAD/MAD design with a food-effect cohort.',
         created=t('2026-02-09T10:12:00')),
    dict(id=2, protocol_no='LVB-110-AMD-201', project_cd='LVAMD2', drug='LV-110 Ophthalmic Solution',
         sponsor='Lumivista Bio Co., Ltd.', population='patient',
         title='A Phase 2, Multicenter, Randomized, Double-Masked Study of LV-110 Ophthalmic Solution '
               'in Subjects with Neovascular (Wet) Age-Related Macular Degeneration',
         indication='Neovascular (Wet) Age-Related Macular Degeneration',
         comments='Twice-daily topical dosing; anti-VEGF rescue per protocol criteria.',
         created=t('2026-01-19T14:30:00')),
    dict(id=3, protocol_no='DMX-AD-101', project_cd='DMXAD1', drug='DX-415',
         sponsor='Dermaxis Pharma, Inc.', population='patient',
         title='A Phase 1b, Randomized, Double-Blind, Placebo-Controlled, Single and Multiple Ascending '
               'Dose Study of DX-415 in Adults with Moderate-to-Severe Atopic Dermatitis',
         indication='Moderate-to-Severe Atopic Dermatitis',
         comments='SAD portion locked; MAD portion ongoing at other sites.',
         created=t('2025-01-06T11:05:00')),
]
STUDY = {s['id']: s for s in STUDIES}

SPONSOR_PEOPLE = {
    1: [('Elena Marsh', 'Clinical Operations Lead')],
    2: [('Hyunwoo Jeon', 'Clinical Development Director'), ('Mina Song', 'Clinical Project Manager')],
    3: [('Paul Brennan', 'Director, Clinical Operations')],
}

# ── Sites ────────────────────────────────────────────────────────────────────────
# id, name, address, stage, created — 사이트 번호는 스터디별이라 study_site 에서 매김
SITES = [
    (1, 'Harborview Clinical Pharmacology Unit',
     '2200 Seawall Parkway, 3rd-5th Floor, Baltimore, MD 21230', 'OFFICIAL', '2026-02-10T09:30:00'),
    (2, 'Northfield Research Institute',
     '880 Quarry Bend Drive, Suite 140, Rockville, MD 20850', 'OFFICIAL', '2026-08-31T10:00:00'),
    (3, 'Cedar Valley Eye Associates',
     '4410 W. Juniper Lane, Suite 210, Oklahoma City, OK 73118', 'OFFICIAL', '2026-01-20T09:00:00'),
    (4, 'Lakeshore Retina Center',
     '1575 N. Harbor Point Blvd, Suite 600, Chicago, IL 60614', 'OFFICIAL', '2026-01-20T09:10:00'),
    (5, 'Summit Dermatology Research',
     '3901 Ridgecrest Road, Suite 105, Fayetteville, AR 72703', 'OFFICIAL', '2025-01-07T10:00:00'),
    (6, 'Bayside Skin & Allergy Clinic',
     '6120 Coral Tide Way, Suite 300, San Diego, CA 92121', 'OFFICIAL', '2025-01-07T10:20:00'),
    (7, 'Meridian University Medical Center',
     '1900 Founders Hall Drive, Columbus, OH 43210', 'OFFICIAL', '2026-06-15T13:00:00'),
    (8, 'Riverbend Ophthalmology Group',
     '725 Millrace Court, Suite 2B, Nashville, TN 37203', 'OFFICIAL', '2026-09-28T15:40:00'),
    (9, 'Pinecrest Clinical Trials',
     '58 Larkspur Avenue, Suite 400, Raleigh, NC 27601', 'CANDIDATE', '2026-10-01T11:00:00'),
    (10, 'Northgate Compounding Pharmacy',
     '1180 Mill Pond Road, Ramsey, NJ 07446', 'OFFICIAL', '2026-01-15T09:00:00'),
]
# 약국 (site.is_pharmacy) — 스터디 사이트로 배정하지 않고 study_site.pharmacy_id 로 연결
PHARMACIES = {10}
SITE = {s[0]: s for s in SITES}
# 튜플 칸 위치는 여기서만 다룸 — SITES 모양이 바뀌면 이 두 줄만 고치면 됨
SITE_NAME = {sid: name for sid, name, *_ in SITES}
SITE_ADDRESS = {sid: addr for sid, _, addr, *_ in SITES}

SITE_PEOPLE = {
    1: {'Laura Whitfield': 'Principal Investigator', 'Priya Raman': 'Associate Project Manager',
        'Nathan Brooks': 'Senior Clinical Research Coordinator',
        'Gerald Okonkwo': 'Sr. Director, Clinical Laboratory', 'Marcus Delgado': 'Director of Pharmacy',
        'Yvonne Petrakis': 'Technical Laboratory Director',
        'Daria Holloway': 'Project Manager, Bioanalysis',
        'Kendra Simmons': 'Clinical Research Director and Recruitment'},
    2: {'Samuel Reyes': 'Principal Investigator', 'Tara Lindqvist': 'Clinical Research Coordinator',
        'Felix Ortega': 'Pharmacy Manager'},
    3: {'Gregory Hale': 'Principal Investigator', 'Anil Mehta': 'Sub-Investigator',
        'Megan Ostrowski': 'Clinical Research Coordinator', 'Lily Carver': 'Clinical Research Coordinator'},
    4: {'Catherine Doyle': 'Principal Investigator', 'Ryan Fitzgerald': 'Clinical Research Coordinator',
        'Tomasz Nowak': 'Ophthalmic Photographer'},
    5: {'Victor Lang': 'Principal Investigator', 'Jessica Poole': 'Primary Study Coordinator',
        'Rina Castillo': 'Unblinded Pharmacist'},
    6: {'Amelia Ward': 'Principal Investigator', 'Carlos Mendes': 'Clinical Research Coordinator',
        'Hye-jin Ahn': 'Sub-Investigator'},
    7: {'Nadia Kovacs': 'Principal Investigator', 'Owen Gallagher': 'Lead Project Manager',
        'Isabel Moreno': 'Clinical Research Coordinator', 'Derek Huang': 'Lead Pharmacist'},
}

# study, site, cra, pi, crc, crc_phone, crc_email, created
STUDY_SITES = [
    (1, 1, BRIAN, 'Laura Whitfield, MD, PhD', 'Nathan Brooks', '410-555-0142',
     'nbrooks@harborview-cpu.example', '2026-02-10T10:00:00'),
    (1, 2, BRIAN, 'Samuel Reyes, MD', 'Tara Lindqvist', '301-555-0177',
     'tlindqvist@northfield-ri.example', '2026-08-31T10:30:00'),
    (2, 3, EMILY, 'Gregory Hale, MD', 'Megan Ostrowski', '405-555-0119',
     'mostrowski@cedarvalleyeye.example', '2026-01-20T09:30:00'),
    (2, 4, KEVIN, 'Catherine Doyle, MD', 'Ryan Fitzgerald', '312-555-0163',
     'rfitzgerald@lakeshoreretina.example', '2026-01-20T09:40:00'),
    (2, 7, EMILY, 'Nadia Kovacs, MD', 'Isabel Moreno', '614-555-0128',
     'imoreno@meridian-umc.example', '2026-06-15T13:30:00'),
    # CRA 미배정 사이트 — 대시보드의 "CRA 없는 사이트" 확인용
    (2, 8, None, 'Henry Whitaker, MD', None, None, None, '2026-09-28T16:00:00'),
    (3, 5, SARAH, 'Victor Lang, MD', 'Jessica Poole', '479-555-0136',
     'jpoole@summitderm.example', '2025-01-07T11:00:00'),
    (3, 6, JASON, 'Amelia Ward, MD', 'Carlos Mendes', '858-555-0181',
     'cmendes@baysideskin.example', '2025-01-07T11:10:00'),
]

# (study, site) → 그 사이트를 맡는 약국
SITE_PHARMACY = {(2, 3): 10, (2, 4): 10, (2, 7): 10}

# 아직 사이트 번호가 없는 (PSV 단계) (study, site) — PSV 리포트만 만들 수 있음
CANDIDATE_SITES = {(1, 2), (2, 8)}

# 스터디 PD (최종 리뷰·승인) — 스터디당 1명. PM/PA 리뷰는 PD 가 아닌 PM 이 맡음
PD = OLIVIA

# study, user, role, created — PD 는 role 'PM' 이면서 PD 로 지정
STUDY_MEMBERS = [
    (1, GRACE, 'PM', '2026-02-09T10:20:00'), (1, MICHAEL, 'PM', '2026-02-09T10:21:00'),
    (1, BRIAN, 'CRA', '2026-02-09T10:22:00'), (1, OLIVIA, 'PM', '2026-02-09T10:23:00'),
    (2, DANIEL, 'PM', '2026-01-19T14:40:00'), (2, OLIVIA, 'PM', '2026-01-19T14:41:00'),
    (2, EMILY, 'CRA', '2026-01-19T14:42:00'), (2, KEVIN, 'CRA', '2026-01-19T14:43:00'),
    (3, RACHEL, 'PM', '2025-01-06T11:10:00'), (3, OLIVIA, 'PM', '2025-01-06T11:11:00'),
    (3, SARAH, 'CRA', '2025-01-06T11:12:00'), (3, JASON, 'CRA', '2025-01-06T11:13:00'),
]

# ── Template building blocks ─────────────────────────────────────────────────────
# field = (answer_type, field_label, response, is_required)
SEL = ('SINGLE_SELECT', 'Response', 'Y,N,N/A', True)
TA = ('TEXTAREA', 'Comment', None, False)
STD = (SEL, TA)


def TAL(label):
    return ('TEXTAREA', label, None, False)


def NUM(label):
    return ('NUMBER', label, None, False)


def DT(label):
    return ('DATE', label, None, False)


def MULTI(label, choices):
    return ('MULTI_SELECT', label, choices, False)


def TABLE(label, *columns, required=True):
    """표 입력칸 — columns 는 (label, type[, choices]). type: TEXT / SELECT / TEXTAREA. key 는 c1, c2 … (앱과 같음)"""
    cols = [{'key': f'c{i}', 'label': c[0], 'type': c[1], 'choices': list(c[2]) if len(c) > 2 else []}
            for i, c in enumerate(columns, 1)]
    return ('TABLE', label, None, required, cols)


def Q(key, text, *fields):
    return (key, text, fields or STD)


# 질문 아래 안내문 (template_question.note) — 질문 key 별
QUESTION_NOTES = {
    'ipmv_snapshot': 'Legend: X = IP preparation and corresponding record reviewed during the review period; '
                     'N/A = Not applicable during the review period.',
}


# 상태마다 인원 수(NUMBER) 바로 뒤에 그 상태의 detail(TEXT) — 순서는 status_counts 와 같아야 함
SUBJECT_STATUSES = ['Screened', 'In-screening', 'Screen Failed', 'Enrolled', 'Ongoing', 'Completed',
                    'Early Terminated']
SUBJECT_STATUS = Q('subject_status', 'Subject status at the time of the visit',
                   *[f for st in SUBJECT_STATUSES
                     for f in (NUM(st), ('TEXT', f'{st} - Details', None, False))],
                   TAL('Comments'))


def psv_sections(healthy):
    database_q = ("Is this study site's healthy participant database enough to support sponsor enrollment goals?"
                  if healthy else
                  "Is this site's patient population sufficient to support sponsor enrollment goals?")
    return [
        ('Site Accessibility', [
            Q('psv_access', 'Were all departments/locations required for study conduct visited/accessed?'),
            Q('psv_other_loc', 'Are there any other locations where the study is conducted?'),
        ]),
        ('Protocol and Study Procedures', [
            Q('psv_cda', 'Was a confidentiality agreement in place?', SEL, DT('CDA Execution Date'), TA),
            Q('psv_protocol', 'Were protocol content, study design, and objectives discussed?'),
            Q('psv_procedures', 'Were study procedures discussed?'),
        ]),
        ('Recruitment', [
            Q('psv_recruit_goal', 'Were study recruitment goals and timelines discussed?',
              SEL, NUM('Expected Enrollment (subjects/month)'), TA),
            Q('psv_database', database_q),
            Q('psv_ie_concern', 'Did the investigator or study staff identify specific inclusion/exclusion or '
                                'protocol requirements that may affect the recruitment or retention of subjects?'),
            Q('psv_strategy', 'Does this site have a specific strategy to identify and recruit subjects for this study?'),
        ]),
        ('Investigator and Study Staff', [
            Q('psv_pi_qual', 'Were the qualifications and experience of the investigator discussed?'),
            Q('psv_staff', 'Does this site have adequate, experienced, and qualified staff to conduct the study?'),
            Q('psv_gcp', 'Are the investigator and the site staff trained in ICH-GCP?'),
        ]),
        ('Site Facilities and Operations', [
            Q('psv_equipment', 'Does this site have any concerns for the calibration and use of the required '
                               'study-specific equipment?'),
            Q('psv_emergency', 'In case of acute emergency, are there equipment and/or qualified staff available onsite?'),
            Q('psv_local_lab', 'Does this site have any concerns for the use of local laboratories?'),
            Q('psv_sops', 'Does this site have clinical research SOPs?'),
            Q('psv_inspection', 'Has this site been audited or inspected by regulatory agencies?'),
            Q('psv_ae_icf', 'Are there any concerns for AE reporting and ICF processes of this site?'),
        ]),
        ('Institutional Review Board (IRB)/Independent Ethics Committee (IEC) and Agreements', [
            Q('psv_central_irb', 'Does the site accept a central IRB for the study?'),
            Q('psv_other_board', 'Are there additional institutional committees or departmental review boards '
                                 'involved in the protocol review process?'),
        ]),
        ('Documents/Data Management/Monitoring', [
            Q('psv_source_type', 'Was the type of source documents identified?',
              SEL, MULTI('Source Document Type', 'Paper,EMR,eSource,Other'), TA),
            Q('psv_source_access', "How will source documentation be accessible by (delegated) monitors, "
                                   "sponsor's auditors, and regulatory authorities?"),
        ]),
        ('Investigational Product (IP)', [
            Q('psv_ip_storage', 'Is the IP storage location secured with limited access and equipped with an alarm '
                                'or notification system alerting for temperature excursions or power outages?'),
            Q('psv_ip_proc', 'Does this site have procedures for IP receipt, handling, storage, dispensation, '
                             'accountability, destruction/disposal, return, and documentation?'),
            Q('psv_unblinded', 'Does this site have an unblinded pharmacist or designated person for the IP preparation?'),
            Q('psv_ip_prep', 'Can the site perform protocol-specific IP preparation and administration procedures '
                             'as required?'),
        ]),
        ('Overall Comment and Recommendation', [
            Q('psv_pi_interest', 'After reviewing the protocol, study procedures, recruitment expectations, and '
                                 'participation requirements, is the investigator still interested in participating '
                                 'in the study?'),
            Q('psv_recommend', 'Based on the information obtained during the visit, does KCRN recommend that this '
                               'site participate in this study?',
              SEL, TAL('Monitor Comment'), TAL('Supervisor Comment')),
        ]),
    ]


def siv_sections():
    return [
        ('General Information', [
            Q('siv_changes', 'Have there been any significant changes since the Pre-Study Visit?'),
            Q('siv_followup', 'Were there any follow-up issues from the Pre-Study Visit?'),
            Q('siv_irb', 'Has IRB/IEC approval of the current protocol version and informed consent form (ICF) '
                         'been obtained?', SEL, DT('IRB Approval Date'), TA),
            Q('siv_pending', 'Are there any site-level pending items that may delay site activation or screening?'),
        ]),
        ('Protocol and Study Procedures', [
            Q('siv_objectives', 'Were the study objectives, design, and endpoints discussed?'),
            Q('siv_ie', 'Were the inclusion and exclusion criteria discussed?'),
            Q('siv_soa', 'Were the Schedule of Activities and all study procedures discussed, including the sequence '
                         'and timing of assessments for each scheduled visit?'),
            Q('siv_conmed', 'Were prohibited medications discussed, as applicable?'),
            Q('siv_other_items', 'Were there any discussion items on other protocol sections to be reported to Sponsor?'),
        ]),
        ('Regulatory Requirements', [
            Q('siv_inv_oblig', "Were the Investigator's obligations discussed?"),
            Q('siv_gcp', 'Were the ICH/GCP requirements discussed?'),
            Q('siv_icf', 'Was the informed consent procedure discussed/reviewed?'),
            Q('siv_essential', 'Were the essential documents required before site activation reviewed?'),
        ]),
        ('Recruitment', [
            Q('siv_timeline', 'Was the study timeline reviewed and agreed?'),
            Q('siv_enroll_rate', 'Were the expected enrollment rate, screen-failure rate, and enrollment procedures '
                                 'reviewed, including any updates since site selection/PSV?'),
            Q('siv_recruit_problem', 'Were any potential problems in subject recruitment identified?'),
            Q('siv_retention', 'Were potential challenges in subject retention and follow-up discussed?'),
        ]),
        ('Monitoring', [
            Q('siv_mon_freq', 'Were the frequency, activities, and requirements of monitoring visits discussed?'),
            Q('siv_source_access', 'Were the source documentation and site access arrangements for monitoring '
                                   'visits discussed?'),
            Q('siv_data_entry', 'Were the expectations of data entry and query resolution discussed?'),
        ]),
        ('SAE Reporting Procedures', [
            Q('siv_ae_def', 'Were the definitions of AE/SAE as per protocol discussed?'),
            Q('siv_sae', 'Were the SAE, pregnancy, and pregnancy outcome reporting procedures discussed?'),
        ]),
        ('Laboratory', [
            Q('siv_safety_lab', 'Were the procedures for safety lab tests, including blood/urine collection, '
                                'processing, storage, and shipping, discussed to the extent currently available?'),
            Q('siv_pk', 'Were PK sample collection, processing, and shipment procedures discussed?'),
        ]),
        ('Investigational Product', [
            Q('siv_ip', 'Were the investigational product (IP) and its handling, storage, accountability, shipping, '
                        'and re-supply procedures discussed?'),
            Q('siv_ip_admin', "Was the investigational product's administration process discussed?"),
            Q('siv_ip_other', 'Was there any other discussion held for the IP?'),
        ]),
        ('Database', [
            Q('siv_edc_train', 'Were site staff trained on the EDC system and eDiary/ePRO system, as applicable?'),
            Q('siv_edc_concern', 'Were there any concerns about using the EDC system?'),
            Q('siv_ediary', 'Were there any concerns about using the eDiary?'),
        ]),
        ('Study Documents & Supplies', [
            Q('siv_isf', 'Was the Investigational Site File (ISF) binder reviewed?'),
            Q('siv_doa', 'Was the Delegation of Authority (DoA) log confirmed to be current and complete with all '
                         'required signatures and dates?'),
            Q('siv_missing_docs', 'Were there any missing/incorrect documents in the ISF binder at this stage?'),
            Q('siv_supplies', 'Were all applicable study supplies adequately available at the site, including '
                              'IP-related materials, laboratory/PK supplies, subject diaries, eCRF completion '
                              'guidelines, and SAE/pregnancy reporting forms?'),
        ]),
    ]


def imv_sections(lab, images, next_visit):
    sections = [
        ('Subject Status Snapshot', [SUBJECT_STATUS]),
        ('Monitoring Plan Compliance', [
            Q('imv_plan', 'Was this monitoring visit conducted in compliance with the monitoring plan?'),
        ]),
        ('Screening and Enrollment', [
            Q('imv_recruit', "Is the site's recruitment rate satisfactory since the last visit?"),
            Q('imv_retention', 'Is the subject retention rate in line with study expectations?'),
        ]),
        ('Informed Consent', [
            Q('imv_new_icf', 'Is there any newly signed Informed Consent since the last visit?'),
            Q('imv_icf_ok', 'Were current and correct IRB/IEC approved Informed Consent Forms completed with no errors?'),
        ]),
        ('Source Document and Data Review', [
            Q('imv_source', 'Were all source documents available, accurate, and complete?'),
            Q('imv_crf_timely', 'Have CRFs been completed within the specified timeframe confirmed during the SIV?'),
            Q('imv_queries', 'Are there any outstanding queries from your review?'),
        ]),
        ('Study Conduct and GCP Compliance', [
            Q('imv_eligibility', "Has each subject's eligibility for participation been verified?"),
            Q('imv_proc_concern', 'Were any concerns/questions about study procedures identified during this visit?'),
            Q('imv_pd', 'Have any protocol deviations been identified since the last visit?'),
        ]),
        ('Safety Reporting', [
            Q('imv_safety_review', 'Was a review of safety events (e.g., AEs, SAEs) conducted during the visit?'),
            Q('imv_med_decision', 'Are relevant medical and study conduct decisions, including (serious) AE causality '
                                  'and dose modification, routinely and appropriately conducted by medically qualified '
                                  'and delegated site staff?'),
            Q('imv_conmed', 'Is the site documenting concomitant medications and treatments associated with '
                            '(serious) adverse events as required?'),
            Q('imv_new_sae', 'Have any new SAEs been identified since the last visit?'),
        ]),
        ('Regulatory/eRegulatory Binder Review', [
            Q('imv_binder', 'Was the Regulatory/eRegulatory binder reviewed for accuracy and completeness?'),
            Q('imv_doa', 'Is the Site Staff Signature and Delegation of Authority Form complete and up to date?'),
            Q('imv_etmf', 'Are there any documents collected for the electronic Trial Master File (eTMF)?'),
        ]),
        ('Study Supplies / Equipment / Facilities', [
            Q('imv_other_fac', 'Were facilities, including satellite sites, pharmacy, and labs, other than the main '
                               'site visited during the IMV?'),
            Q('imv_adequate', 'Are the staff, facilities, and equipment still adequate?'),
            Q('imv_supplies', 'Are the study supplies (e.g., lab kits, subject diary) adequate?'),
        ]),
        ('Investigational Product (IP) Management and Accountability', [
            Q('imv_ip_acc', 'Was IP accountability performed during this visit?'),
            Q('imv_ip_inventory', "Is the site's inventory of IP adequate and within current expiry dates?"),
            Q('imv_ip_integrity', 'Was IP found acceptable without integrity issues (e.g., no damage, quality '
                                  'concerns, temperature deviations)?'),
            Q('imv_compliance', 'Were there any significant concerns for subject compliance based on IP records and '
                                'subject eDiary/ePRO or paper diary?'),
        ]),
    ]
    lab_questions = []
    if lab:
        lab_questions.append(Q('imv_lab', 'Were there any concerns about safety laboratory tests?'))
    if images:
        lab_questions.append(Q('imv_images', 'Were there any concerns about uploading images to the central '
                                             'imaging portal?'))
    if lab_questions:
        sections.append(('Laboratory and Image Uploads' if images else 'Laboratory', lab_questions))
    oversight = [
        Q('imv_pi_meeting', 'Did you meet with the PI to discuss relevant progress/findings?'),
        Q('imv_site_review', 'Were site progress/findings reviewed with the appropriate site staff?'),
    ]
    if next_visit:
        oversight.append(Q('imv_next_visit', 'Has the next monitoring visit been scheduled?',
                           SEL, DT('Planned Visit Date'), TA))
    sections.append(('Study Oversight', oversight))
    return sections


def cov_sections():
    return [
        ('Subject Status Snapshot', [SUBJECT_STATUS]),
        ('Monitoring Plan Compliance', [
            Q('cov_plan', 'Was this close-out visit conducted in compliance with the monitoring plan?'),
        ]),
        ('Informed Consent', [
            Q('cov_icf', 'Was the original signed informed consent (all applicable versions) present for all '
                         'subjects with no errors?'),
        ]),
        ('Source Document / eCRF Review', [
            Q('cov_source', 'Were all source documents and data (eCRF) available, accurate, and complete?'),
            Q('cov_sdv', 'Were all data verified against source documents without remaining queries?'),
            Q('cov_pd', 'Had all protocol deviations been reviewed and followed up appropriately?'),
            Q('cov_dblock', 'Had the database lock occurred?', SEL, DT('Database Lock Date'), TA),
            Q('cov_pi_signoff', 'Has the PI signed off on all study data for the Site as required?'),
        ]),
        ('Safety Reporting', [
            Q('cov_ae_recon', 'Have all AEs / SAEs / Safety Events been appropriately identified, recorded, reviewed, '
                              'and fully reconciled by the Investigator, and reported in accordance with the protocol '
                              'and IRB requirements?'),
            Q('cov_unresolved', 'Have any unresolved safety events been identified that require additional follow-up?'),
            Q('cov_pi_remind', 'Was the Investigator reminded of his/her responsibilities to ensure adequate medical '
                               'care to the patients after trial completion and to follow up on all ongoing '
                               'SAEs/Safety Events/AEs to resolution/stabilization as required by the protocol?'),
        ]),
        ('Regulatory Review', [
            Q('cov_isf', 'Was the Investigator Site File (ISF) binder compared to the Electronic Trial Master File '
                         '(eTMF) and found complete and accurate?'),
            Q('cov_doa', 'Was the final Delegation of Authority Log reviewed?'),
            Q('cov_fdf', 'Were the financial disclosure forms for the PI and Sub-Is reviewed?'),
            Q('cov_retention', 'Were the records retention requirements reviewed with the Investigator?'),
            Q('cov_irb_close', 'Was the IRB site closure report completed and submitted?',
              SEL, DT('IRB Close-out Acknowledged'), TA),
            Q('cov_publication', 'Was the publication policy discussed with the Investigator?'),
        ]),
        ('Study Supplies / Equipment / Facilities', [
            Q('cov_supplies', "Were all study-provided items returned/destroyed or arranged in accordance with the "
                              "Sponsor's instructions/institutional requirements?"),
            Q('cov_access', 'Has access to electronic study systems (e.g., EDC) been revoked or inactivated for all '
                            'applicable study staff?'),
        ]),
        ('Investigational Product (IP) Management and Accountability', [
            Q('cov_ip_final', 'Was final IP accountability completed and all records reconciled with no discrepancies?'),
            Q('cov_ip_dispo', 'Has all remaining IP been appropriately disposed of, returned, or transferred, '
                              'ensuring no IP is left on Site?'),
        ]),
        ('Follow-up Activities', [
            Q('cov_staff_change', 'Were there any changes in the study staff or facilities since the last visit and '
                                  'were they documented appropriately (DoA Log, IRB, training, etc.)?'),
            Q('cov_audit_notify', 'Was the Investigator advised to notify the Sponsor/KCRN immediately if contacted '
                                  'for regulatory authority audit/inspection or site changes such as site affiliation, '
                                  'retirement, hospital closure, etc.?'),
            Q('cov_docs', 'Were the required documents listed in the study-specific plans collected prior to/during '
                          'the COV?'),
            Q('cov_payments', 'Have all site payments been processed?'),
            Q('cov_review', 'Were overall site performance and responsibilities, including outstanding actions, '
                            'reviewed with the Investigator and site staff?'),
        ]),
    ]


def header_config(study_population=True, site_no=True):
    return json.dumps({
        'studyInfo': {'client': True, 'protocolNo': True, 'projectCd': True, 'drug': True,
                      'studyPopulation': study_population},
        'siteInfo': {'piName': True, 'siteName': True, 'siteNo': site_no, 'siteAddress': True},
        'tripInfo': {'dateOfVisit': True, 'typeOfVisit': True, 'monitor': True, 'coMonitor': True,
                     'visitLocation': True, 'visitAttendees': True, 'sitePersonnel': True},
    }, separators=(',', ':'))


def ipmv_header_config():
    """IPMV 는 사이트가 아니라 약국 방문 — 사이트 정보·사이트 인원 없이, 장소는 Visit Location"""
    return json.dumps({
        'studyInfo': {'client': True, 'protocolNo': True, 'projectCd': True, 'drug': True, 'studyPopulation': False},
        'siteInfo': {'piName': False, 'siteName': False, 'siteNo': False, 'siteAddress': False},
        'tripInfo': {'dateOfVisit': True, 'typeOfVisit': False, 'monitor': True, 'coMonitor': False,
                     'visitLocation': True, 'visitAttendees': True, 'sitePersonnel': False},
    }, separators=(',', ':'))


VISIT_MARK = ('X', 'N/A')
# Yes/No/N/A + 코멘트 표시 + 세부 내용 — 양식의 체크리스트 한 줄. Action Item 은 질문마다 붙는 기능으로 (AI question=)
IPMV_CHECK = (('SINGLE_SELECT', 'Response', 'Yes,No,N/A', True),
              ('MULTI_SELECT', 'Comments', 'Comments', False),
              ('TEXTAREA', 'Details', None, False))


def ipmv_sections():
    """IPMV 는 제목 없는 섹션 하나에 질문만 (title None)"""
    def check(key, text):
        return (key, text, IPMV_CHECK)
    return [
        (None, [
            Q('ipmv_snapshot', 'IP Compounding/Review Snapshot – Since Previous IPMV',
              TABLE('Snapshot', ('Subject No.', 'TEXT'), ('Random Code', 'TEXT'),
                    ('V2', 'SELECT', VISIT_MARK), ('V3', 'SELECT', VISIT_MARK), ('V4', 'SELECT', VISIT_MARK),
                    ('Comments', 'TEXTAREA'))),
            check('ipmv_records', 'Since the previous visit, applicable randomization and IP preparation records were '
                                  'reviewed and found complete and accurate, including verification of the Master '
                                  'Randomization List, applicable vial/lot information, Pharmacy Inventory Log, and '
                                  'Compounding Log.'),
            check('ipmv_accountability', 'IP accountability and inventory records were reviewed and reconciled with '
                                         'the applicable IP preparation and pharmacy use/inventory records.'),
            check('ipmv_storage', 'IP storage conditions and temperature records were reviewed, with no excursion or '
                                  'other concern identified.'),
            check('ipmv_handling', 'IP was appropriately stored, handled, and prepared in accordance with the '
                                   'applicable randomization and IP preparation records.'),
            check('ipmv_blinding', 'Blinding was maintained, and no unblinded information was disclosed to blinded '
                                   'personnel.'),
            check('ipmv_filing', 'Required pharmacy/IP records were complete, current, and appropriately filed, '
                                 'including applicable compounding, inventory/accountability, and temperature records.'),
            Q('ipmv_overall', 'Overall comments',
              ('MULTI_SELECT', 'None', 'None', False), ('TEXTAREA', 'Comments', None, False)),
        ]),
    ]


# key, study, type, version, active, nickname, created, creator, header, sections
TEMPLATES = [
    ('A_PSV', 1, 'PSV', 1, True, 'Initial release', '2026-02-16T10:30:00', GRACE, header_config(True, site_no=False), psv_sections(True)),
    ('A_SIV', 1, 'SIV', 1, True, 'Initial release', '2026-04-20T15:10:00', GRACE, header_config(True), siv_sections()),
    ('A_IMV', 1, 'IMV', 1, True, 'Initial release', '2026-06-15T09:45:00', GRACE, header_config(True),
     imv_sections(lab=True, images=False, next_visit=True)),
    ('A_COV', 1, 'COV', 1, True, 'Initial release', '2026-06-15T10:05:00', GRACE, header_config(True), cov_sections()),

    ('B_PSV', 2, 'PSV', 1, True, 'Initial release', '2026-01-26T11:00:00', DANIEL, header_config(False, site_no=False), psv_sections(False)),
    ('B_SIV', 2, 'SIV', 1, True, 'Initial release', '2026-03-30T16:20:00', DANIEL, header_config(False), siv_sections()),
    ('B_IMV1', 2, 'IMV', 1, False, 'IMV template 27Apr2026', '2026-04-27T10:00:00', DANIEL, header_config(False),
     imv_sections(lab=False, images=False, next_visit=False)),
    ('B_IMV2', 2, 'IMV', 2, True, 'Added lab/imaging upload checks and next-visit date', '2026-07-20T14:00:00', DANIEL,
     header_config(False), imv_sections(lab=True, images=True, next_visit=True)),
    ('B_COV', 2, 'COV', 1, True, 'Initial release', '2026-06-30T14:30:00', DANIEL, header_config(False), cov_sections()),
    ('B_IPMV', 2, 'IPMV', 1, True, 'Initial release', '2026-08-25T10:00:00', DANIEL, ipmv_header_config(),
     ipmv_sections()),

    ('C_PSV', 3, 'PSV', 1, True, 'Initial release', '2025-01-13T10:00:00', RACHEL, header_config(False, site_no=False), psv_sections(False)),
    ('C_SIV', 3, 'SIV', 1, True, 'Initial release', '2025-02-24T13:15:00', RACHEL, header_config(False), siv_sections()),
    ('C_IMV', 3, 'IMV', 1, True, 'Initial release', '2025-05-05T09:20:00', RACHEL, header_config(False),
     imv_sections(lab=True, images=False, next_visit=True)),
    ('C_COV', 3, 'COV', 1, True, 'Initial release', '2025-11-10T11:40:00', RACHEL, header_config(False), cov_sections()),
]

# ── Default answers (리포트별로 덮어씀) ─────────────────────────────────────────
# 값은 질문의 입력칸 순서대로. 짧으면 나머지 칸은 비워 둠
DEFAULTS = {
    'PSV': {
        'psv_access': ('Y', 'The Monitor toured the areas required for study conduct, including the examination '
                            'rooms, sample processing area, drug storage room, and coordinator offices. Facilities '
                            'were adequate.'),
        'psv_other_loc': ('N', 'All study procedures will be conducted at the main site.'),
        'psv_cda': ('Y', None, 'The CDA was executed before the visit.'),
        'psv_protocol': ('Y', 'Protocol content, study design, and objectives were reviewed with the PI; no questions '
                              'were raised.'),
        'psv_procedures': ('Y', 'Study procedures and the Schedule of Activities were reviewed with the PI and site '
                                'staff. No concerns were raised.'),
        'psv_recruit_goal': ('Y', None, 'Recruitment goals and timelines were discussed; the site expects to meet the '
                                        'planned enrollment timeline.'),
        'psv_database': ('Y', 'The site confirmed that its patient population is sufficient to support the enrollment '
                              'goals.'),
        'psv_ie_concern': ('N', 'No eligibility criteria were identified as likely to affect recruitment or retention.'),
        'psv_strategy': ('Y', 'The site will identify candidates through chart review and physician referrals, '
                              'followed by a pre-screening phone call.'),
        'psv_pi_qual': ('Y', None),
        'psv_staff': ('Y', 'The site has Sub-Investigators, study coordinators, a regulatory specialist, and pharmacy '
                           'support with experience in similar studies.'),
        'psv_gcp': ('Y', 'All study staff have current ICH-GCP training certificates.'),
        'psv_equipment': ('N', 'Required equipment is calibrated and maintained under the site\'s preventive '
                               'maintenance program.'),
        'psv_emergency': ('Y', 'Emergency equipment and ACLS-certified staff are available on site.'),
        'psv_local_lab': ('N', 'Safety laboratory samples will be sent to the central laboratory; no local laboratory '
                               'concerns.'),
        'psv_sops': ('Y', "The site's SOPs will be reviewed at the SIV."),
        'psv_inspection': ('N', 'The site has not been inspected by a regulatory agency in the last five years.'),
        'psv_ae_icf': ('N', None),
        'psv_central_irb': ('Y', 'The site will use the central IRB.'),
        'psv_other_board': ('N', None),
        'psv_source_type': ('Y', '["EMR"]', 'Clinical notes are kept in the EMR; study-specific worksheets will be '
                                            'used where needed.'),
        'psv_source_access': ('Y', "The Monitor will receive read-only EMR access after completing the site's "
                                   "training."),
        'psv_ip_storage': ('Y', 'The IP storage room is locked with access limited to delegated staff, and '
                                'temperature is monitored continuously with alarm notification.'),
        'psv_ip_proc': ('Y', 'The site has written procedures covering IP receipt, storage, dispensing, '
                             'accountability, and return/destruction.'),
        'psv_unblinded': ('Y', 'A designated unblinded pharmacist will prepare the IP.'),
        'psv_ip_prep': ('Y', 'The site confirmed it can perform protocol-specific IP preparation and administration.'),
        'psv_pi_interest': ('Y', 'The PI confirmed continued interest in participating.'),
        'psv_recommend': ('Y', 'The PI and staff are experienced and the facilities are adequate. The site is '
                               'recommended for participation.',
                          "Agree with the Monitor's recommendation."),
    },
    'SIV': {
        'siv_changes': ('N', None),
        'siv_followup': ('N', None),
        'siv_irb': ('Y', None, 'The current protocol and ICF were approved by the central IRB.'),
        'siv_pending': ('N', 'No pending items are expected to delay site activation.'),
        'siv_objectives': ('Y', 'Study objectives, design, and endpoints were reviewed; no issues were raised.'),
        'siv_ie': ('Y', 'Eligibility criteria were reviewed with the Investigator and study team; no questions were '
                        'raised.'),
        'siv_soa': ('Y', 'The Schedule of Activities and all study procedures were reviewed; the site confirmed the '
                         'visit windows are feasible.'),
        'siv_conmed': ('Y', 'Prohibited and permitted medications were reviewed; no questions were raised.'),
        'siv_other_items': ('N', None),
        'siv_inv_oblig': ('Y', None),
        'siv_gcp': ('Y', None),
        'siv_icf': ('Y', 'The informed consent process was reviewed; consent must be obtained before any study '
                         'procedure.'),
        'siv_essential': ('Y', 'Essential documents required before activation were reviewed and found complete.'),
        'siv_timeline': ('Y', None),
        'siv_enroll_rate': ('Y', 'Expected enrollment and screen-failure rates were reviewed; no changes since the PSV.'),
        'siv_recruit_problem': ('N', 'No recruitment problems were identified.'),
        'siv_retention': ('Y', 'Retention and follow-up requirements were discussed; no challenges were identified.'),
        'siv_mon_freq': ('Y', "Monitoring visit frequency and scheduling were discussed; the site requested at least "
                              "two weeks' notice."),
        'siv_source_access': ('Y', 'Source documentation and Monitor access arrangements were agreed.'),
        'siv_data_entry': ('Y', 'The site agreed to enter data within 5 business days of each visit and to resolve '
                                'queries within 5 business days.'),
        'siv_ae_def': ('Y', None),
        'siv_sae': ('Y', 'SAEs must be reported to KCRN Safety within 24 hours of awareness.'),
        'siv_safety_lab': ('Y', 'Central laboratory collection, processing, and shipping procedures were reviewed.'),
        'siv_pk': ('Y', 'PK sample collection, processing, and shipment procedures were reviewed.'),
        'siv_ip': ('Y', 'IP handling, storage, accountability, shipping, and re-supply procedures were reviewed.'),
        'siv_ip_admin': ('Y', 'The IP administration process was reviewed with the site.'),
        'siv_ip_other': ('N', None),
        'siv_edc_train': ('Y', 'Site staff were trained on the EDC system.'),
        'siv_edc_concern': ('N', None),
        'siv_ediary': ('N', None),
        'siv_isf': ('Y', 'The ISF binder was reviewed with the coordinator.'),
        'siv_doa': ('Y', 'The DoA log was complete, signed, and dated.'),
        'siv_missing_docs': ('N', None),
        'siv_supplies': ('Y', 'Study supplies, including lab kits and SAE/pregnancy forms, were available on site.'),
    },
    'IMV': {
        'imv_plan': ('Y', 'This visit was conducted in accordance with the monitoring plan.'),
        'imv_recruit': ('Y', "Recruitment is in line with the site's projected rate."),
        'imv_retention': ('Y', 'All enrolled subjects remain active; no retention concerns.'),
        'imv_new_icf': ('N', 'No new ICFs were signed since the last visit.'),
        'imv_icf_ok': ('Y', 'All ICFs reviewed were the current IRB-approved version and were completed correctly.'),
        'imv_source': ('Y', 'Source documents were available, accurate, and complete for the visits reviewed.'),
        'imv_crf_timely': ('Y', 'CRFs were entered within the agreed timeframe.'),
        'imv_queries': ('N', 'No outstanding queries.'),
        'imv_eligibility': ('Y', 'Eligibility was verified for all subjects enrolled since the last visit.'),
        'imv_proc_concern': ('N', None),
        'imv_pd': ('N', 'No protocol deviations were identified since the last visit.'),
        'imv_safety_review': ('Y', 'AEs were reviewed against source; no new AEs were identified.'),
        'imv_med_decision': ('Y', None),
        'imv_conmed': ('Y', 'Concomitant medications are documented as required.'),
        'imv_new_sae': ('N', None),
        'imv_binder': ('Y', 'The Regulatory Binder was reviewed and is current.'),
        'imv_doa': ('Y', 'No changes to delegated staff since the last visit.'),
        'imv_etmf': ('N', None),
        'imv_other_fac': ('N/A', None),
        'imv_adequate': ('Y', 'Staff, facilities, and equipment remain adequate.'),
        'imv_supplies': ('Y', 'Study supplies are adequate and within expiry.'),
        'imv_ip_acc': ('Y', 'IP accountability was performed with no discrepancies.'),
        'imv_ip_inventory': ('Y', 'IP inventory is adequate and within expiry.'),
        'imv_ip_integrity': ('Y', 'No IP integrity issues or temperature excursions were identified.'),
        'imv_compliance': ('N', 'No subject compliance concerns.'),
        'imv_lab': ('N', 'No concerns about safety laboratory tests.'),
        'imv_images': ('N', 'All required images were uploaded to the imaging portal.'),
        'imv_pi_meeting': ('Y', 'The Monitor met with the PI to review progress and findings.'),
        'imv_site_review': ('Y', 'Findings and follow-up items were reviewed with the study coordinator.'),
        'imv_next_visit': ('Y', None, None),
    },
    'IPMV': {},
    'COV': {
        'cov_plan': ('Y', 'The close-out visit was conducted in accordance with the monitoring plan.'),
        'cov_icf': ('Y', 'Original signed ICFs for all subjects and versions were present with no errors.'),
        'cov_source': ('Y', 'All source documents and eCRF data were available and complete.'),
        'cov_sdv': ('Y', 'All data were verified against source; no queries remain open.'),
        'cov_pd': ('Y', 'All PDs were reviewed and the final PD log was collected.'),
        'cov_dblock': ('Y', None, None),
        'cov_pi_signoff': ('Y', 'The PI signed off on all study data.'),
        'cov_ae_recon': ('Y', 'All AEs were reconciled by the Investigator and reported as required. No SAEs were '
                              'reported.'),
        'cov_unresolved': ('N', 'No unresolved safety events.'),
        'cov_pi_remind': ('Y', None),
        'cov_isf': ('Y', 'The ISF was reconciled against the eTMF and found complete.'),
        'cov_doa': ('Y', None),
        'cov_fdf': ('Y', None),
        'cov_retention': ('Y', 'Record retention requirements were reviewed; records will be stored on site for at '
                               'least 15 years.'),
        'cov_irb_close': ('Y', None, 'The IRB site closure report was submitted and acknowledged.'),
        'cov_publication': ('Y', None),
        'cov_supplies': ('Y', 'All study-provided supplies were destroyed or returned per sponsor instructions; '
                              'documentation was collected.'),
        'cov_access': ('Y', 'EDC and portal access was deactivated for all site staff.'),
        'cov_ip_final': ('Y', 'Final IP accountability was completed with no discrepancies.'),
        'cov_ip_dispo': ('Y', 'No IP remains on site.'),
        'cov_staff_change': ('N', None),
        'cov_audit_notify': ('Y', None),
        'cov_docs': ('Y', 'All required close-out documents were collected.'),
        'cov_payments': ('N', 'Final payment reconciliation is in progress.'),
        'cov_review': ('Y', None),
    },
}


# ── Report helpers ───────────────────────────────────────────────────────────────
def site_org(site_id):
    return SITE_NAME[site_id] + ' (Site)'


CRO_ORG = 'KCRN Research, Inc. (CRO)'


def attendees(site_id, site_names, cro_names, sponsor_study=None, sponsor_names=(), remote=()):
    """이름만 받아 기관/직함을 붙임. remote 에 든 이름은 원격 참석 (report_attendee.is_remote)"""
    out = [(site_org(site_id), n, SITE_PEOPLE[site_id][n], n in remote) for n in site_names]
    cro_titles = dict(USER_TITLE, **{'Hana Ryu': 'Project Associate'})
    out += [(CRO_ORG, n, cro_titles[n], n in remote) for n in cro_names]
    if sponsor_study:
        sponsor = STUDY[sponsor_study]['sponsor'] + ' (Sponsor)'
        people = dict(SPONSOR_PEOPLE[sponsor_study])
        out += [(sponsor, n, people[n], n in remote) for n in sponsor_names]
    return out


def AI(key, identified=None, desc=None, interim=None, assigned=None, status='OPEN', resolved=None, question=None):
    """리포트 조치 항목. 같은 key 가 다시 나오면 같은 트래커 항목을 가져온 것으로 봄. question = 체크한 질문 key"""
    return dict(key=key, identified=identified, desc=desc, interim=interim, assigned=assigned,
                status=status, resolved=resolved, question=question)


def approved_flow(cra, pm, created, submitted, review, approved):
    """PM 리뷰 → PD 에게 넘김 → PD 승인. 넘긴 시각은 리뷰 시작과 승인의 중간"""
    return [('CREATED', created, cra, None), ('SUBMITTED', submitted, cra, None),
            ('REVIEW_STARTED', review, pm, None), ('SENT_TO_PD', midpoint(review, approved), pm, None),
            ('APPROVED', approved, PD, None)]


def midpoint(a, b):
    ta, tb = datetime.fromisoformat(a), datetime.fromisoformat(b)
    return (ta + (tb - ta) / 2).replace(microsecond=0).isoformat()


def status_counts(screened, sf, enrolled, ongoing, completed, et, comment=None,
                  in_screening=0, details=None):
    """details: {'Screen Failed': '...'} 처럼 SUBJECT_STATUSES 의 이름으로"""
    counts = dict(zip(SUBJECT_STATUSES, (screened, in_screening, sf, enrolled, ongoing, completed, et)))
    details = details or {}
    assert set(details) <= set(SUBJECT_STATUSES), details
    out = []
    for st in SUBJECT_STATUSES:
        out += [counts[st], details.get(st)]
    return (*out, comment)


# ── Reports ──────────────────────────────────────────────────────────────────────
# 사이트별로 방문일 순서대로 둠 — 조치 항목 트래커는 마지막으로 언급된 상태를 따름
REPORTS = []


def report(**kw):
    REPORTS.append(kw)


# ===== Study 1 (ALT-207, healthy volunteers) — SITE-001 Harborview =====
report(
    study=1, site=1, type='PSV', template='A_PSV', visit_type='ON_SITE', visit_date='2026-03-10',
    attendees=attendees(1, ['Laura Whitfield', 'Priya Raman', 'Nathan Brooks', 'Gerald Okonkwo', 'Marcus Delgado',
                            'Yvonne Petrakis', 'Daria Holloway', 'Kendra Simmons'],
                        ['Brian Kwon', 'Grace Park', 'Michael Han', 'Hana Ryu']),
    answers={
        'psv_access': ('Y',
            'After the PSV meeting, the Monitor toured the facility with the site staff, visiting the participant '
            'dormitories, laboratory workstations, sample collection rooms, nurse stations, physical examination '
            'rooms, recreation areas, food preparation stations, and the offices where the CRCs and PI/Sub-Is are '
            'located.\n\n'
            'The facility has several identical screening rooms where the PI and Sub-Investigators conduct screening '
            'assessments, and private consultation rooms where participants can discuss questions or concerns. '
            'Blood collection takes place in the adjacent phlebotomy suite, urine collection in designated restrooms, '
            'and 12-lead ECG and vital sign assessments in separate procedure rooms. Synchronized digital clocks in '
            'the hallways support accurate documentation of procedure times.\n\n'
            "The check-in area on the 3rd floor has secure lockers for participants' belongings. On admission, staff "
            'inspect belongings and review the house rules described in the ICF. Dormitories are separated by gender, '
            'with smaller private rooms available as needed. The unit has approximately 80 beds across two floors.\n\n'
            'There are three laboratory processing stations, including a dedicated PK processing station. The '
            'Monitor also visited the PBMC and plasma processing area and confirmed adequate equipment and '
            'procedures. The laboratories are CAP-accredited, CLIA-certified, and state-licensed; routine safety '
            'results are typically available within 24 hours.'),
        'psv_other_loc': ('Y',
            'All study procedures will be conducted at the main clinical unit except PK analyses, which will be '
            "performed at the site's affiliated bioanalytical laboratory (7400 Quarry Ridge Road, Columbia, MD 21046). "
            'The vendor for exploratory biomarker analyses has not yet been selected.'),
        'psv_cda': ('Y', '2025-11-18', 'The CDA was executed on 18 Nov 2025.'),
        'psv_protocol': ('Y',
            'Protocol content, study design, and objectives were discussed, and the PI raised no questions.\n\n'
            'The site was informed that the protocol is being amended to reduce the SAD Cohort 6 dose from 800 mg to '
            '600 mg and to clarify the rest period required before ECG measurements. Further updates may follow '
            'after sponsor confirmation and IRB approval. The food-effect (FE) cohort has not been finalized but is '
            'expected to be SAD Cohort 2 or 3.'),
        'psv_procedures': ('Y',
            'The Monitor reviewed the procedures for the SAD, FE, and MAD cohorts with the PI and site staff, '
            'including safety assessments, ambulatory blood pressure monitoring (ABPM; SAD and FE cohorts only) and '
            'related staff training, and PK/PD sample handling. No concerns or questions were raised.'),
        'psv_recruit_goal': ('Y', 16,
            'The site expects to enroll the required number of participants on the planned timeline. An internal '
            'scheduling meeting is planned for next week to review the full clinical timeline, which will be shared '
            'with the sponsor and KCRN shortly afterwards.'),
        'psv_database': ('Y',
            'The site estimates that 22–26 participants will need to be screened to enroll 8 participants per cohort '
            'and confirmed that its healthy volunteer database is sufficient to meet these goals.'),
        'psv_ie_concern': ('Y',
            'The site noted that inclusion criterion #5 (eGFR ≥ 90 mL/min/1.73 m²) may slow recruitment, as it '
            'usually screens participants with an eGFR ≥ 80 mL/min/1.73 m². In previous studies this higher threshold '
            'limited recruitment. KCRN will share the concern with the sponsor.'),
        'psv_strategy': ('Y',
            'The site will run pre-screening visits by telehealth (phone or video) to review the ICF, medical history, '
            'demographics, and key eligibility criteria. Eligible participants will then be scheduled for on-site '
            'screening.\n\n'
            'The site clarified that a screen failure (SF) applies only to participants who signed the ICF and had '
            'laboratory samples collected. Participants who sign the ICF but do not attend on-site screening are '
            'partial SFs and are not compensated; those who do not sign the ICF are not counted as SFs.'),
        'psv_staff': ('Y',
            'The site has Sub-Investigators, study coordinators, regulatory specialists, recruitment staff, nursing '
            'staff, pharmacists, a laboratory director, pharmacy and laboratory technicians, and other essential '
            'support staff.'),
        'psv_gcp': ('Y',
            'All new staff complete ICH-GCP training within 30 days of hire, and training is reviewed annually. '
            'Training records are maintained by the Quality Department; protocol-specific training logs are kept in '
            'the study binder.'),
        'psv_equipment': ('Y',
            'The ABPM device vendor has been selected and the site is finalizing the contract. The vendor will train '
            'site staff, who will in turn train participants. The site will update KCRN on the contract status after '
            'the PSV.'),
        'psv_emergency': ('Y', 'Site staff are trained on the emergency SOP, and crash carts are available on each floor.'),
        'psv_local_lab': ('N',
            'Safety laboratory samples will be collected and analyzed at the local laboratory. PK samples will be '
            'stored under the required conditions before shipment, and a sample manifest will be provided after each '
            'cohort. The site has sufficient long-term storage capacity if biomarker samples must be held until '
            'study completion.'),
        'psv_sops': ('Y', 'The site will upload its SOPs to the shared portal for the Monitor to review at the SIV.'),
        'psv_inspection': ('Y',
            'The most recent regulatory inspection was a site-level FDA inspection in 2025. The related documentation '
            'was requested for review at the SIV.'),
        'psv_central_irb': ('Y', 'The site will use a central IRB, with submissions managed by the site and overseen by KCRN.'),
        'psv_source_type': ('Y', '["eSource"]',
            'The site uses a 21 CFR Part 11 compliant eSource system for study data and a document-sharing portal for '
            'regulatory documents. The site will provide annotated CRFs for KCRN review before the eSource build is '
            'finalized.'),
        'psv_source_access': ('N/A',
            'The Monitor will be given portal access after completing the required training at the SIV, and eSource '
            'access once the annotated CRFs are finalized and system training is complete.'),
        'psv_ip_storage': ('Y',
            'Temperatures are monitored and recorded 24/7, alarms notify staff of excursions, and an on-call staff '
            'member is always available. Backup generators maintain storage conditions during power outages. The '
            'Monitor may request temperature logs at any time.'),
        'psv_ip_proc': ('Y',
            'The site has written SOPs for all IP procedures, including storage at 2–8°C. The Monitor will review '
            'pharmacy procedures and documentation in detail at the SIV.'),
        'psv_unblinded': ('Y',
            'The whole pharmacy team will be unblinded, and the randomization list will be provided directly to the '
            'pharmacy. KCRN unblinded staff will handle any unblinded inquiries with the pharmacy. Because the '
            'Monitor is blinded, IP assignment records will be verified at the Close-Out Visit; the KCRN unblinded '
            'manager may oversee IP accountability remotely during the study.'),
        'psv_ip_prep': ('Y',
            'The Monitor reviewed protocol-specific IP preparation and administration, including storage '
            'requirements, dosing formulations, and the volume of water given with each dose. The pharmacy designee '
            'raised no concerns.'),
        'psv_pi_interest': ('Y', 'The PI expressed strong interest in participating in this study.'),
        'psv_recommend': ('Y',
            "Given the PI's and staff's experience with similar studies, the site is qualified to participate. The "
            'facility is well maintained, and departments are accredited by the appropriate organizations.',
            'KCRN has worked with this site on several studies with positive results. The site communicates openly '
            'and responsively, which is especially valuable for healthy volunteer studies with tight timelines. The '
            'PI has extensive pulmonology experience, and the site staff appear highly engaged.'),
    },
    actions=[
        AI('a1_pbmc', '2026-03-10', "Provide the site's standard procedure for PBMC processing.",
           'Mar 12: Procedure received from the site and forwarded to the sponsor for information.',
           'Site', 'RESOLVED', '2026-03-16'),
        AI('a1_timeline', '2026-03-10', 'Provide the updated study timeline.',
           'Mar 16: Updated clinical timeline received from the site.', 'Site', 'RESOLVED', '2026-03-16'),
    ],
    events=approved_flow(BRIAN, GRACE, '2026-03-11T09:20:00', '2026-03-16T17:45:00',
                         '2026-03-17T10:05:00', '2026-03-17T11:40:00'),
)

report(
    study=1, site=1, type='SIV', template='A_SIV', visit_type='ON_SITE', visit_date='2026-05-12',
    attendees=attendees(1, ['Laura Whitfield', 'Nathan Brooks', 'Priya Raman', 'Marcus Delgado', 'Kendra Simmons'],
                        ['Brian Kwon', 'Grace Park'], 1, ['Elena Marsh'], remote=['Elena Marsh']),
    answers={
        'siv_followup': ('N', 'Both PSV action items (PBMC processing procedure and updated timeline) were resolved '
                              'before the SIV.'),
        'siv_irb': ('Y', '2026-04-28', 'Protocol v1.1 (including the SAD Cohort 6 dose change) and the corresponding '
                                       'ICF were approved by the central IRB on 28 Apr 2026.'),
        'siv_pending': ('N', 'No pending items are expected to delay screening. The ABPM device contract was executed '
                             'on 30 Apr 2026, and vendor training was completed on 8 May 2026.'),
        'siv_ie': ('Y', 'The Monitor reviewed the eligibility criteria. The sponsor confirmed that the eGFR ≥ 90 '
                        'mL/min/1.73 m² threshold will remain unchanged, and the site will apply it as written.'),
        'siv_soa': ('Y', 'The Monitor reviewed the Schedule of Activities, including in-house confinement (Day -1 to '
                         'Day 5), serial PK sampling, ECG rest periods, and ABPM placement for the SAD and FE cohorts. '
                         'The site confirmed the visit windows are feasible.'),
        'siv_conmed': ('Y', 'Prohibited medications, including the 14-day washout for OTC products and supplements, '
                            'were reviewed. No questions were raised.'),
        'siv_icf': ('Y', 'Participants will be consented on site at the screening visit after the telehealth '
                         'pre-screen. No issues were raised.'),
        'siv_timeline': ('Y', 'First screening is planned for the week of 26 May 2026, with SAD Cohort 1 dosing '
                              'targeted for 9 Jun 2026.'),
        'siv_recruit_problem': ('N', 'No recruitment issues are anticipated. The site will track the effect of the '
                                     'eGFR criterion on screen-failure rates.'),
        'siv_retention': ('Y', 'Retention risk is low during confinement; the site will use reminder calls and texts '
                               'for outpatient follow-up visits.'),
        'siv_mon_freq': ('Y', 'Monitoring visits will follow each SAD cohort and the midpoint of each MAD cohort. The '
                              "site requested at least two weeks' notice."),
        'siv_source_access': ('Y', 'The Monitor completed eSource and portal training during the SIV; access was '
                                   'granted on 13 May 2026.'),
        'siv_data_entry': ('Y', 'Data will be entered in eSource in real time; queries are to be resolved within 3 '
                                'business days.'),
        'siv_sae': ('Y', 'SAEs must be reported to KCRN Safety within 24 hours of awareness and should not be delayed '
                         'while supporting documents are collected.'),
        'siv_pk': ('Y', 'PK sample collection, centrifugation, aliquoting, and -70°C storage were reviewed. A sample '
                        'manifest will accompany each shipment. PK kits were received on 7 May 2026.'),
        'siv_ip': ('Y', 'IP receipt, storage (2–8°C), accountability, and re-supply were reviewed with the Director of '
                        'Pharmacy. The initial IP shipment arrived on 6 May 2026 within temperature range.'),
        'siv_ip_admin': ('Y', 'Doses will be given orally with 240 mL of water under fasted conditions, except in the '
                              'FE cohort. The pharmacy will prepare doses per the pharmacy manual.'),
        'siv_edc_train': ('Y', 'Site staff completed EDC training; access will be granted once training logs are '
                               'submitted.'),
        'siv_ediary': ('N/A', 'An eDiary is not used in this study.'),
        'siv_doa': ('Y', 'The DoA log was signed and dated by the PI on 12 May 2026.'),
        'siv_supplies': ('Y', 'Lab kits, PK supplies, and SAE/pregnancy forms were available on site.'),
    },
    actions=[
        AI('a1_edc_logs', '2026-05-12', 'Submit EDC training logs for account activation.',
           'May 15: Training logs received; EDC accounts activated.', 'Site', 'RESOLVED', '2026-05-15'),
    ],
    events=approved_flow(BRIAN, GRACE, '2026-05-13T08:50:00', '2026-05-18T16:30:00',
                         '2026-05-19T09:40:00', '2026-05-20T14:15:00'),
)

report(
    study=1, site=1, type='IMV', template='A_IMV', visit_type='ON_SITE',
    visit_date='2026-07-14', visit_end_date='2026-07-15',
    attendees=attendees(1, ['Laura Whitfield', 'Nathan Brooks', 'Priya Raman'], ['Brian Kwon']),
    answers={
        'subject_status': status_counts(31, 15, 16, 8, 8, 0,
            'SAD Cohorts 1 and 2 dosed (8 participants each). Cohort 1 completed follow-up; Cohort 2 is in follow-up.'),
        'imv_plan': ('Y', 'First IMV, conducted after SAD Cohort 1 completed follow-up, per the monitoring plan.'),
        'imv_recruit': ('Y', 'Cohorts 1 and 2 were fully enrolled on schedule; 31 participants were screened to '
                             'enroll 16.'),
        'imv_new_icf': ('Y', '31 participants signed ICF v1.1 (28 Apr 2026).'),
        'imv_icf_ok': ('N', 'The ICF for participant 101-014 was missing the time of consent. The site documented '
                            'the time in a note to file signed by the person who obtained consent.'),
        'imv_source': ('Y', 'Source data were 100% verified for Cohort 1 (all visits) and Cohort 2 (through Day 5).'),
        'imv_queries': ('Y', '12 queries were raised, mainly on vital-sign time points; the site is resolving them.'),
        'imv_eligibility': ('Y', 'Eligibility was verified for all 16 dosed participants.'),
        'imv_pd': ('Y', 'Two minor protocol deviations:\n'
                        '• 101-005: Day 2 PK sample collected 6 minutes outside the window\n'
                        '• 101-011: ECG rest period 4 minutes shorter than required\n'
                        'Both were recorded on the PD log.'),
        'imv_safety_review': ('Y', 'Four mild AEs (headache ×2, nausea, catheter-site bruising) were verified against '
                                   'source; all have resolved.'),
        'imv_conmed': ('Y', 'Acetaminophen given for headache was recorded on the CM log.'),
        'imv_etmf': ('Y', 'Collected: PD log, site visit log, and Cohort 1 dose-escalation meeting minutes.'),
        'imv_supplies': ('Y', 'PK kits are sufficient for two more cohorts; re-supply will be requested before SAD '
                              'Cohort 5.'),
        'imv_ip_acc': ('Y', 'IP accountability is performed by the KCRN unblinded monitor; the blinded Monitor '
                            'confirmed dosing times against eSource.'),
        'imv_compliance': ('N/A', 'All doses were administered in clinic under direct observation.'),
        'imv_lab': ('N', 'No concerns; safety lab results were reviewed by the PI within 24 hours.'),
        'imv_pi_meeting': ('Y', 'The Monitor met the PI to review Cohort 1 safety data ahead of the dose-escalation '
                                'meeting.'),
        'imv_next_visit': ('Y', '2026-09-15', 'Next IMV planned after SAD Cohort 4 dosing.'),
    },
    actions=[
        AI('a1_icf_time', '2026-07-14', 'File a note to file for the missing time of consent (101-014).',
           'Jul 17: NTF signed and filed in the subject binder.', 'Site', 'RESOLVED', '2026-07-17'),
        AI('a1_queries', '2026-07-14', 'Resolve EDC queries raised during IMV1.', None, 'Site'),
    ],
    events=approved_flow(BRIAN, MICHAEL, '2026-07-16T09:05:00', '2026-07-21T18:20:00',
                         '2026-07-23T10:10:00', '2026-07-24T15:45:00'),
)

# 리뷰 중 — PM 이 직접 고친 이력(EDITED)과 코멘트가 있음. 제출본과 현재 값이 달라 변경 표시가 보임
IMV2_A_SAFETY_FINAL = (
    'Participant 101-027 (SAD Cohort 4) had a moderate ALT elevation (3.2× ULN) on Day 3, assessed by the PI as '
    'possibly related. It was followed to resolution on Day 10 and reviewed by the dose-escalation committee before '
    'Cohort 5. Three other mild AEs (headache, dizziness, dry mouth) were verified and have resolved.')
report(
    study=1, site=1, type='IMV', template='A_IMV', visit_type='ON_SITE', visit_date='2026-09-15',
    attendees=attendees(1, ['Laura Whitfield', 'Nathan Brooks'], ['Brian Kwon']),
    answers={
        'subject_status': status_counts(64, 32, 32, 8, 24, 0,
            'SAD Cohorts 1–4 dosed. Cohorts 1–3 completed follow-up; Cohort 4 is in follow-up.'),
        'imv_plan': ('Y', 'Second IMV, conducted after SAD Cohort 4 dosing per the monitoring plan.'),
        'imv_recruit': ('Y', 'Cohorts 3 and 4 were fully enrolled; 33 participants were screened to enroll 16.'),
        'imv_new_icf': ('Y', '33 participants signed ICF v1.1 since the last visit.'),
        'imv_source': ('Y', 'Source data were verified for Cohort 2 follow-up and Cohorts 3–4 through Day 5.'),
        'imv_queries': ('Y', 'All IMV1 queries are closed. Five new queries were raised on ABPM upload times.'),
        'imv_safety_review': ('Y', IMV2_A_SAFETY_FINAL),
        'imv_med_decision': ('Y', 'Causality for the ALT elevation was assessed by the PI and documented in eSource.'),
        'imv_etmf': ('Y', 'Collected: Cohort 2–3 dose-escalation meeting minutes and the updated PD log.'),
        'imv_supplies': ('N', 'PK kits for Cohort 5 are low (6 remaining). Re-supply was requested from the central '
                              'lab on 15 Sep 2026.'),
        'imv_ip_acc': ('Y', 'IP accountability is performed by the KCRN unblinded monitor; dosing times were '
                            'confirmed against eSource.'),
        'imv_compliance': ('N/A', 'All doses were administered in clinic under direct observation.'),
        'imv_lab': ('Y', 'The repeat ALT for 101-027 was drawn 2 hours outside the Day 7 window. The PI confirmed it '
                         'did not affect the safety assessment.'),
        'imv_pi_meeting': ('Y', 'The Monitor and PI reviewed the ALT case and the timing of the Cohort 5 '
                                'dose-escalation meeting.'),
        'imv_next_visit': ('Y', '2026-11-10', 'Next IMV planned after SAD Cohort 6 dosing.'),
    },
    actions=[
        AI('a1_queries', interim='Sep 15: All IMV1 queries confirmed closed.', status='RESOLVED',
           resolved='2026-09-15'),
        AI('a1_pk_kits', '2026-09-15', 'Confirm receipt of the PK kit re-supply before Cohort 5 dosing.', None, 'KCRN'),
    ],
    events=[('CREATED', '2026-09-16T10:00:00', BRIAN, None),
            ('SUBMITTED', '2026-09-21T18:10:00', BRIAN, None),
            ('REVIEW_STARTED', '2026-09-23T09:30:00', GRACE, None),
            ('EDITED', '2026-09-24T14:05:00', GRACE, 'Corrected the ALT onset day to Day 3 per eSource.')],
    snapshots={1: {'imv_safety_review': ('Y', IMV2_A_SAFETY_FINAL.replace('on Day 3', 'on Day 4'))}},
    comments=[('2026-09-23T09:42:00', GRACE,
               'Brian, can you confirm whether the site reported the ALT elevation to the sponsor medical monitor? '
               'If so, please add the date to the safety review answer.'),
              ('2026-09-23T13:15:00', BRIAN,
               'The site emailed the medical monitor on 18 Sep 2026. Since the report is in review, feel free to add '
               'it directly, or send it back and I will update it.')],
)

# ===== Study 1 — SITE-002 Northfield (제출만 된 PSV — PM 대기 목록용) =====
report(
    study=1, site=2, type='PSV', template='A_PSV', visit_type='REMOTE', visit_date='2026-09-24',
    location='Video conference (Microsoft Teams)',
    attendees=attendees(2, ['Samuel Reyes', 'Tara Lindqvist', 'Felix Ortega'], ['Brian Kwon', 'Michael Han']),
    answers={
        'psv_access': ('N/A', 'The PSV was conducted remotely. The site gave a virtual tour of the 36-bed clinical '
                              'unit, procedure rooms, sample processing laboratory, and pharmacy.'),
        'psv_cda': ('Y', '2026-08-25', 'The CDA was executed on 25 Aug 2026.'),
        'psv_recruit_goal': ('Y', 12, 'The site can enroll one cohort every three weeks; the clinical calendar will be '
                                      'confirmed once the contract is signed.'),
        'psv_database': ('Y', 'The site maintains a database of about 4,500 healthy volunteers, 60% of them aged '
                              '18–45, and expects no difficulty meeting cohort targets.'),
        'psv_ie_concern': ('Y', 'As at SITE-001, the site expects the eGFR ≥ 90 mL/min/1.73 m² criterion to increase '
                                'the screen-failure rate.'),
        'psv_source_type': ('Y', '["Paper","eSource"]', 'Vital signs and ECGs are captured in eSource; dosing and '
                                                        'meal records are on paper worksheets.'),
        'psv_inspection': ('Y', 'An FDA BIMO inspection in 2023 closed with no Form 483 observations.'),
        'psv_recommend': ('Y', 'The site has relevant Phase 1 experience and adequate capacity. It is recommended as '
                               'a second site for the MAD portion.', None),
    },
    actions=[AI('a2_cv', '2026-09-24', "Provide the PI's CV and medical license.", None, 'Site')],
    events=[('CREATED', '2026-09-25T11:00:00', BRIAN, None), ('SUBMITTED', '2026-09-29T16:20:00', BRIAN, None)],
)

# ===== Study 2 (LV-110, wet AMD) — SITE-003 Cedar Valley =====
report(
    study=2, site=3, type='PSV', template='B_PSV', visit_type='ON_SITE', visit_date='2026-02-10',
    attendees=attendees(3, ['Gregory Hale', 'Anil Mehta', 'Megan Ostrowski', 'Lily Carver'],
                        ['Emily Jang', 'Daniel Cho']),
    answers={
        'psv_access': ('Y', 'The Monitor toured the clinic, including the imaging suite (OCT, fundus photography, '
                            'FFA), the ETDRS visual acuity lanes, the injection rooms, the drug storage room, and the '
                            'coordinator offices.'),
        'psv_cda': ('Y', '2025-12-02', 'The CDA was executed on 2 Dec 2025.'),
        'psv_recruit_goal': ('Y', 3, 'The site expects to screen 3–4 subjects per month from its existing wet AMD '
                                     'population.'),
        'psv_database': ('Y', 'The practice sees about 120 new wet AMD diagnoses a year, most of them treatment-naive '
                              'at presentation.'),
        'psv_ie_concern': ('Y', 'The PI noted that the BCVA upper limit (78 letters) may exclude some newly diagnosed '
                                'patients with good vision.'),
        'psv_equipment': ('N', "The site's two OCT units are certified for central reading; imaging technicians will "
                               "complete certification before the SIV."),
        'psv_source_type': ('Y', '["Paper","EMR"]', 'Clinical notes are kept in the EMR; BCVA worksheets will be '
                                                    'completed on paper source.'),
        'psv_unblinded': ('N/A', 'The study is double-masked with identical bottles; no unblinded pharmacist is '
                                 'required.'),
        'psv_ip_prep': ('Y', 'IP is dispensed as ready-to-use eye-drop bottles; no preparation is needed.'),
        'psv_recommend': ('Y', 'The site has an experienced retina team and a large wet AMD population; facilities '
                               'and imaging equipment are adequate.',
                          'Approved. Activate once imaging certification is complete.'),
    },
    actions=[AI('b3_cert', '2026-02-10', 'Complete OCT/FP imaging certification for the imaging technicians.',
                'Apr 6: Certification received from the reading center.', 'Site', 'RESOLVED', '2026-04-06')],
    events=approved_flow(EMILY, DANIEL, '2026-02-11T09:30:00', '2026-02-16T17:05:00',
                         '2026-02-18T10:20:00', '2026-02-19T11:00:00'),
)

report(
    study=2, site=3, type='SIV', template='B_SIV', visit_type='ON_SITE', visit_date='2026-04-21', co_monitor=KEVIN,
    attendees=attendees(3, ['Gregory Hale', 'Anil Mehta', 'Megan Ostrowski', 'Lily Carver'],
                        ['Emily Jang', 'Kevin Moon', 'Daniel Cho'], 2, ['Hyunwoo Jeon', 'Mina Song'],
                        remote=['Hyunwoo Jeon', 'Mina Song']),
    answers={
        'siv_irb': ('Y', '2026-03-24', 'Protocol v1.0 and the ICF were approved by the central IRB on 24 Mar 2026.'),
        'siv_soa': ('Y', 'The Monitor reviewed the Schedule of Activities, including BCVA, OCT, fundus photography, '
                         'and FFA at each visit and the rescue-treatment criteria. The site confirmed the visit '
                         'windows are feasible.'),
        'siv_ip': ('Y', 'IP is a multi-dose eye-drop bottle stored at 2–8°C on site and at home. Re-supply will be '
                        'requested at least two weeks in advance.'),
        'siv_ip_admin': ('Y', 'Subjects will be trained to instill one drop in the study eye twice daily and to '
                              'record each dose in the eDiary.'),
        'siv_edc_train': ('Y', 'Site staff were trained on the EDC and the eDiary app.'),
        'siv_ediary': ('Y', 'Some elderly subjects may need help installing the eDiary app. A paper back-up diary is '
                            'available.'),
        'siv_doa': ('N', 'The DoA log is pending the PI signature and will be sent by email.'),
    },
    actions=[AI('b3_doa', '2026-04-21', 'Provide the signed DoA log.', 'Apr 23: Signed DoA log received.',
                'Site', 'RESOLVED', '2026-04-23')],
    events=approved_flow(EMILY, DANIEL, '2026-04-22T09:00:00', '2026-04-27T15:40:00',
                         '2026-04-29T09:15:00', '2026-04-30T10:30:00'),
)

report(
    study=2, site=3, type='IMV', template='B_IMV1', visit_type='ON_SITE', visit_date='2026-07-01',
    attendees=attendees(3, ['Gregory Hale', 'Lily Carver'], ['Emily Jang']),
    answers={
        'subject_status': status_counts(4, 1, 3, 3, 0, 0,
            '03-001 screen-failed (Inc #3). 03-002 dosed 11 Jun 2026; 03-004 dosed 24 Jun 2026; 03-003 dosed '
            '25 Jun 2026.'),
        'imv_plan': ('Y', 'First IMV, conducted after the first subjects were dosed.'),
        'imv_recruit': ('Y', 'Four subjects screened in the first five weeks, in line with the expected 3–4 per month.'),
        'imv_new_icf': ('Y', '03-001, 03-002, 03-003, and 03-004 signed ICF v1.0.'),
        'imv_source': ('Y', 'Screening, Visit 1, and Visit 2 were verified for 03-002, 03-003, and 03-004, and '
                            'Screening for 03-001.'),
        'imv_queries': ('Y', 'Several missing EDC fields and queries were discussed with the site.'),
        'imv_proc_concern': ('Y', "On the BCVA worksheets, the site recorded '0' for the last line read but did not "
                                  "mark unread letters with 'X' as instructed. Staff were retrained."),
        'imv_binder': ('N', 'Pending: financial disclosure forms for the Sub-Investigators and the signed IB v3.0 '
                            'signature page.'),
        'imv_compliance': ('N', 'eDiary entries for all three subjects show twice-daily dosing.'),
        'imv_pi_meeting': ('Y', 'The PI was briefed on the BCVA documentation finding and the outstanding images.'),
    },
    actions=[
        AI('b3_bcva', '2026-07-01', 'Document BCVA scores according to the retrained instructions.', None, 'Site'),
        AI('b3_queries1', '2026-07-01', 'Address EDC queries and complete missing data entry identified during IMV1.',
           None, 'Site'),
        AI('b3_docs', '2026-07-01', 'File missing documents identified during IMV1 (Sub-I FDF, IB v3.0 signature page).',
           None, 'Site'),
        AI('b3_images', '2026-07-01', 'Upload missing FFA (03-004 V2) and OCT (03-002 V2) images to the imaging portal.',
           None, 'Site'),
    ],
    events=approved_flow(EMILY, DANIEL, '2026-07-02T09:10:00', '2026-07-07T17:30:00',
                         '2026-07-09T10:00:00', '2026-07-10T16:20:00'),
)

IMV2_B_SAFETY = (
    'One AE was identified since the last visit:\n'
    '• 03-004 — Acute back pain; onset 9 Jul 2026; ongoing; mild\n\n'
    'The site had not reported the worsening of the study-eye condition found at Visit 4 (19 Aug 2026) for 03-004, '
    'which required rescue treatment. The site confirmed it will report the AE, and the Monitor will follow up.')
IMV2_B_PI_MEETING = (
    'The project team met the PI and CRC by video call. The site attributed slow recruitment to the unpredictable '
    'presentation of eligible patients, physician absences over the summer, and competing studies. The site was not '
    'interested in external advertising but will use the recruitment brochure in the clinic and waiting area.\n\n'
    'The CRC had understood the enrollment goal as 2–3 subjects for the whole study; the Monitor clarified the goal '
    'agreed at the PSV and SIV of about 3 subjects per month. The PI will send an internal reminder asking staff to '
    'refer potentially eligible patients.\n\n'
    "The team also discussed 03-004's low compliance by bottle weight (about 36% from V2 to V3 and 74% from V3 to V4) "
    'despite full dosing in the eDiary. The PI thinks the subject may not be squeezing the bottle firmly enough. The '
    'site will check bottle-weight changes at every return and retrain when use is outside the expected range. The '
    'Monitor will follow up weekly or biweekly on recruitment, upcoming screenings, and IP compliance.')
IMV2_B_POST_VISIT = (
    '\n\n*Post-visit note (3 Sep 2026): 03-002 completed V5 on 2 Sep 2026. The Sub-Investigator saw fluid in the '
    'inferior subfield without a significant change in BCVA or OCT CST. Rescue criteria were not met, so the subject '
    'will be reassessed at V6. On 3 Sep 2026 the site also reported a newly diagnosed wet AMD patient previously '
    'treated for dry AMD in the fellow eye; the site was told to proceed with screening per protocol.')
report(
    study=2, site=3, type='IMV', template='B_IMV2', visit_type='ON_SITE', visit_date='2026-08-27',
    attendees=attendees(3, ['Gregory Hale', 'Megan Ostrowski', 'Lily Carver'], ['Emily Jang', 'Olivia Seo', 'Hana Ryu'],
                        remote=['Olivia Seo', 'Hana Ryu']),
    answers={
        'subject_status': status_counts(5, 2, 3, 3, 0, 0,
            '03-001 and 03-005 screen-failed (Inc #3, BCVA over 78 letters). V5 is scheduled on 2 Sep 2026 for '
            '03-002 and on 17 Sep 2026 for 03-003 and 03-004.'),
        'imv_plan': ('Y', 'This visit took place 8 weeks after the previous one because of slower recruitment. Its '
                          'purpose was to review screening data for newly screened subjects and study data for '
                          'ongoing subjects.'),
        'imv_recruit': ('N', 'Only one subject has been screened since the last visit in July, below the 3–4 subjects '
                             'per month the site committed to at study initiation.'),
        'imv_retention': ('Y', 'All three enrolled subjects remain active, and no retention concerns have been '
                               'identified since the last visit.'),
        'imv_new_icf': ('Y', 'Since the last visit, one subject signed the IRB-approved ICF (revised 12 May 2026):\n'
                             '• 03-005 signed on 9 Jul 2026'),
        'imv_icf_ok': ('Y', 'The ICF for 03-005 was completed correctly, with no errors, and was intact.'),
        'imv_source': ('Y', 'Source documents were available. The Monitor verified the Screening visit for 03-005 and '
                            'Visits 3–4 for 03-002, 03-003, and 03-004.'),
        'imv_crf_timely': ('Y', 'CRFs were completed in the EDC within the agreed timeframe.'),
        'imv_queries': ('Y', 'Minor queries were raised during SDV and EDC review. The Monitor discussed them with the '
                             'site and will follow up until they are resolved.'),
        'imv_eligibility': ('Y', 'Eligibility of 03-005 was confirmed; the subject was correctly documented as a '
                                 'screen failure (Inc #3; BCVA over 78 letters). Before this visit, the Monitor asked the '
                                 "site to file the PI's diagnosis notes supporting eligibility for enrolled subjects; "
                                 'they were confirmed as filed.'),
        'imv_proc_concern': ('Y', 'The BCVA documentation issue from the previous visit recurred despite retraining: on '
                                  "the last line read, the site recorded '0' correct letters but did not mark unread "
                                  "letters with an 'X'. The Monitor reiterated the requirement and confirmed the BCVA "
                                  'results themselves were accurate.\n\n'
                                  'The V3 safety labs for 03-002 and the V4 fundus photography (FP) for 03-003 and '
                                  '03-004 were missed through staff oversight. The Monitor retrained the site staff.'),
        'imv_pd': ('Y', 'Protocol deviations since the last visit:\n'
                        '• 03-002 — Visit 3: safety laboratory tests not performed\n'
                        '• 03-003 — Visit 4: FP not performed (coordinator oversight)\n'
                        '• 03-004 — Visit 4: FP not performed (coordinator oversight)\n'
                        'All were reported and documented on the PD log.'),
        'imv_safety_review': ('Y', IMV2_B_SAFETY + ' The AE was entered in the EDC on 4 Sep 2026.'),
        'imv_med_decision': ('Y', 'At Visit 4 for 03-004, the delegated Sub-Investigator decided to give rescue '
                                  'treatment because the PI was unavailable. The PI later decided to resume the IP.'),
        'imv_conmed': ('N', 'The medication taken for acute back pain (03-004) was not documented. In addition, '
                            '03-004 met rescue criteria #1 and #3 at Visit 4 (32-letter loss and a 134-micron CST '
                            'increase from baseline) and received intravitreal bevacizumab, but the administration was '
                            'not documented. The Monitor asked the site to update the EDC for both items.'),
        'imv_binder': ('N', 'The Regulatory Binder was generally well maintained, and the NTF on the IP beyond-use '
                            'date (BUD) was filed. Still pending:\n'
                            '• Financial disclosure forms for the Sub-Investigators\n'
                            '• IB v3.0 signature page\n'
                            'The IP storage temperature log could not be retrieved during the visit.'),
        'imv_doa': ('Y', 'The DoA log is up to date; no changes in delegated roles since the last visit.'),
        'imv_etmf': ('Y', 'Collected for the eTMF:\n'
                          '• CM and PD logs for 03-002, 03-003, and 03-004\n'
                          '• NTF for 03-002 on an apparent body-weight change between V1 and V2 (documentation error)\n'
                          '• Training logs: EDC User Manual v3.0, Protocol Clarification Letter #1, Protocol v2.0'),
        'imv_adequate': ('Y', 'The main CRC has returned from extended medical leave, and investigators away over the '
                              'summer are back. Facilities and equipment remain adequate.'),
        'imv_supplies': ('Y', 'Central lab kits on site:\n'
                              '• Kit A: 4 (exp. 31 Dec 2026)\n'
                              '• Kit B: 2 (exp. 31 Jan 2027), 3 (exp. 30 Nov 2026)\n'
                              '• Kit C: 3 (exp. 30 Apr 2027)\n'
                              '• Kit D: 3 (exp. 31 Jan 2027)\n'
                              '• Kit E: 1 (exp. 9 Sep 2026)'),
        'imv_ip_acc': ('Y', 'Six returned IP bottles from 03-002, 03-003, and 03-004 (Visits 3 and 4) were reconciled. '
                            "For 03-004, the eDiary showed acceptable compliance, but bottle weights indicated about "
                            '36% (V2–V3) and 74% (V3–V4). The subject was retrained at V3 and V4.'),
        'imv_ip_inventory': ('Y', 'No IP inventory is currently held at the site. The IP beyond-use date was revised '
                                  'to 28 days from preparation; the coordinator is aware and the NTF is filed.'),
        'imv_ip_integrity': ('N', '1. Shipment excursions: IP incident reports for in-transit temperature excursions '
                                  '(03-002 V3 and V4; 03-003 and 03-004 V3 and V4) were reviewed. The sponsor confirmed '
                                  'the IP stayed within its verified stability range. No site-level storage excursions '
                                  'were found.\n\n'
                                  '2. Subject handling: one subject left the IP at room temperature for several hours. '
                                  'Sponsor data support stability for up to 12 weeks at room temperature, so the IP '
                                  'could continue to be used. The Monitor will confirm the subject ID.'),
        'imv_compliance': ('Y', 'eDiary use was generally appropriate. 03-002 also kept personal paper records of '
                                'dosing times, which differ slightly from the eDiary entries. The site will confirm '
                                'with the subject which record is accurate.'),
        'imv_lab': ('Y', 'The V3 safety labs for 03-002 were not performed; this was reported as a PD and the site '
                         'was retrained.'),
        'imv_images': ('N', 'Previously pending FFA (03-004 V2) and OCT (03-002 V2) images, and FP images for 03-003 '
                            'and 03-004, were uploaded to the imaging portal before this visit.'),
        'imv_pi_meeting': ('Y', IMV2_B_PI_MEETING + IMV2_B_POST_VISIT),
        'imv_site_review': ('Y', 'Overall progress, recruitment efforts, and follow-up items were reviewed with the CRC.'),
        'imv_next_visit': ('Y', '2026-10-01', 'Next IMV planned for early October.'),
    },
    actions=[
        AI('b3_bcva', interim='Aug 28: BCVA worksheet still not completed per instructions despite retraining; '
                              'additional retraining provided.'),
        AI('b3_queries1', interim='Aug 28: IMV1 EDC findings confirmed addressed.', status='RESOLVED',
           resolved='2026-08-27'),
        AI('b3_docs', interim='Aug 28: Sub-I FDF and IB v3.0 signature page still pending.'),
        AI('b3_images', interim='Aug 28: Missing FFA and OCT images uploaded and available for review.',
           status='RESOLVED', resolved='2026-08-27'),
        AI('b3_queries2', '2026-08-27', 'Address EDC queries and complete missing data entry identified during IMV2.',
           None, 'Site'),
        AI('b3_ae', '2026-08-27', 'Report worsening of the study-eye condition as an AE for 03-004.', None, 'Site'),
        AI('b3_cm', '2026-08-27', 'Record the rescue medication (bevacizumab) and the back-pain medication for 03-004.',
           None, 'Site'),
        AI('b3_diary', '2026-08-27', 'Confirm with 03-002 which dosing record (paper or eDiary) is accurate and explain '
                                     'the discrepancies.', None, 'Site'),
    ],
    events=[('CREATED', '2026-08-28T09:10:00', EMILY, None),
            ('SUBMITTED', '2026-09-01T21:37:00', EMILY, None),
            ('REVIEW_STARTED', '2026-09-02T10:15:00', DANIEL, None),
            ('REVISION_REQUESTED', '2026-09-03T11:20:00', DANIEL,
             'Safety review: please state when the study-eye AE for 03-004 was entered in the EDC. '
             'Also add the post-visit note on 03-002 V5 to the PI meeting summary.'),
            ('RESUBMITTED', '2026-09-07T16:40:00', EMILY, None),
            ('REVIEW_STARTED', '2026-09-08T09:05:00', DANIEL, None),
            ('SENT_TO_PD', '2026-09-08T14:40:00', DANIEL, None),
            ('APPROVED', '2026-09-08T20:28:00', PD, None)],
    snapshots={1: {'imv_safety_review': ('Y', IMV2_B_SAFETY),
                   'imv_pi_meeting': ('Y', IMV2_B_PI_MEETING)}},
    comments=[('2026-09-02T10:40:00', OLIVIA,
               "Bottle-weight compliance for 03-004 is low for the second visit in a row. Let's raise it with the "
               'sponsor on this week\'s call.'),
              ('2026-09-02T11:05:00', EMILY, "Noted — I'll add it to Thursday's agenda.")],
)

# 작성 중 — 앞부분만 채운 초안
report(
    study=2, site=3, type='IMV', template='B_IMV2', visit_type='ON_SITE', visit_date='2026-10-01',
    attendees=attendees(3, ['Gregory Hale', 'Megan Ostrowski'], ['Emily Jang']),
    only=['subject_status', 'imv_plan', 'imv_recruit', 'imv_retention', 'imv_new_icf', 'imv_icf_ok', 'imv_source'],
    answers={
        'subject_status': status_counts(7, 2, 4, 4, 0, 0, None, in_screening=1, details={
            'In-screening': '03-007 signed ICF on 29 Sep 2026; screening assessments are in progress.',
            'Enrolled': '03-006 screened on 8 Sep 2026 and dosed on 22 Sep 2026.'}),
        'imv_recruit': ('N', 'One subject (03-006) was screened and enrolled since the last visit; recruitment is '
                             'still below target.'),
        'imv_new_icf': ('Y', '03-006 signed the ICF (revised 12 May 2026) on 8 Sep 2026.'),
        'imv_source': ('Y', 'Screening and Visit 1 verified for 03-006; V5 verified for 03-002, 03-003, and 03-004.'),
    },
    actions=[
        AI('b3_bcva', interim='Oct 1: BCVA worksheets for V5 completed correctly.', status='RESOLVED',
           resolved='2026-10-01'),
        AI('b3_docs', interim='Oct 1: IB v3.0 signature page filed; Sub-I FDF still pending.'),
        AI('b3_queries2', interim='Oct 1: 3 of 5 queries resolved.'),
        AI('b3_ae', interim='Sep 4: AE entered in the EDC.', status='RESOLVED', resolved='2026-09-04'),
        AI('b3_cm', interim='Sep 4: Both medications recorded on the CM log and in the EDC.', status='RESOLVED',
           resolved='2026-09-04'),
        AI('b3_diary', interim='Oct 1: Subject confirmed the eDiary times are accurate; NTF pending.'),
    ],
    events=[('CREATED', '2026-10-02T09:40:00', EMILY, None)],
    draft_saved='2026-10-05T18:12:00',
)

# ===== Study 2 — SITE-004 Lakeshore Retina =====
report(
    study=2, site=4, type='PSV', template='B_PSV', visit_type='REMOTE', visit_date='2026-03-03',
    location='Video conference (Zoom)',
    attendees=attendees(4, ['Catherine Doyle', 'Ryan Fitzgerald'], ['Kevin Moon', 'Daniel Cho']),
    answers={
        'psv_access': ('N/A', 'The visit was remote; the site shared photos of the imaging suite and drug storage room.'),
        'psv_cda': ('Y', '2026-01-14', 'The CDA was executed on 14 Jan 2026.'),
        'psv_recruit_goal': ('Y', 4, 'The site expects 4 subjects per month across its two clinic locations.'),
        'psv_database': ('Y', 'The site treats about 200 wet AMD patients a year and pre-identified 15 candidates.'),
        'psv_other_loc': ('Y', 'Some screening visits may take place at the satellite clinic (1200 Elmhurst Road, '
                               'Evanston, IL 60201) using the same certified OCT model.'),
        'psv_recommend': ('Y', 'Strong retina program and a high-volume patient base. Recommended.',
                          'Agree. Confirm satellite clinic imaging certification before the SIV.'),
    },
    events=approved_flow(KEVIN, DANIEL, '2026-03-04T10:00:00', '2026-03-09T15:20:00',
                         '2026-03-10T09:45:00', '2026-03-11T13:30:00'),
)

report(
    study=2, site=4, type='SIV', template='B_SIV', visit_type='ON_SITE', visit_date='2026-05-19', co_monitor=DANIEL,
    attendees=attendees(4, ['Catherine Doyle', 'Ryan Fitzgerald', 'Tomasz Nowak'], ['Kevin Moon', 'Daniel Cho']),
    answers={
        'siv_irb': ('Y', '2026-03-24', 'Protocol v1.0 and the ICF were approved by the central IRB on 24 Mar 2026.'),
        'siv_soa': ('Y', 'Visit procedures were reviewed, including imaging at the satellite clinic. The ophthalmic '
                         'photographer completed reading-center certification on 12 May 2026.'),
        'siv_ediary': ('N', 'The site had no concerns; most of its patients already use the clinic app.'),
        'siv_supplies': ('N', 'Central lab kits had not arrived by the SIV.'),
    },
    actions=[AI('b4_kits', '2026-05-19', 'Confirm receipt of the central lab kits.', 'May 22: Kits received.',
                'Site', 'RESOLVED', '2026-05-22')],
    events=approved_flow(KEVIN, DANIEL, '2026-05-20T09:30:00', '2026-05-26T14:00:00',
                         '2026-05-27T10:10:00', '2026-05-28T11:45:00'),
)

# 재수정 요청 상태
report(
    study=2, site=4, type='IMV', template='B_IMV2', visit_type='ON_SITE', visit_date='2026-09-10',
    attendees=attendees(4, ['Catherine Doyle', 'Ryan Fitzgerald'], ['Kevin Moon']),
    answers={
        'subject_status': status_counts(3, 1, 2, 2, 0, 0,
            details={'Screen Failed': '04-001 screen-failed (Exc #4, prior anti-VEGF within 90 days).'}),
        'imv_plan': ('Y', 'First IMV, conducted within four weeks of the first dosing.'),
        'imv_recruit': ('N', 'Three subjects screened since activation, below the 4 per month projected at the PSV.'),
        'imv_new_icf': ('Y', '04-001, 04-002, and 04-003 signed ICF v2.0.'),
        'imv_source': ('Y', 'Screening through Visit 2 verified for 04-002 and 04-003.'),
        'imv_eligibility': ('Y', 'Eligibility verified for 04-002 and 04-003.'),
        'imv_pd': ('Y', 'One protocol deviation was identified and reported on the PD log.'),
        'imv_images': ('Y', 'The V2 OCT for 04-003 was not uploaded; the site will re-export it from the device.'),
        'imv_next_visit': ('Y', '2026-11-05', None),
    },
    actions=[AI('b4_pd', '2026-09-10', 'Update the PD log with the corrective action for the missed V2 OCT upload.',
                None, 'Site')],
    events=[('CREATED', '2026-09-11T10:30:00', KEVIN, None),
            ('SUBMITTED', '2026-09-16T19:00:00', KEVIN, None),
            ('REVIEW_STARTED', '2026-09-18T10:00:00', DANIEL, None),
            ('REVISION_REQUESTED', '2026-09-18T10:45:00', DANIEL,
             'Protocol deviations: the answer says "one PD" without the subject ID or visit — please add the details. '
             'Eligibility: please list the screening BCVA for 04-002, since it was close to the upper limit.')],
    comments=[('2026-09-18T15:20:00', KEVIN,
               "I'll update it by Monday — waiting on the CRC to confirm the OCT reschedule date.")],
)

# ===== Study 2 — SITE-007 Meridian University =====
report(
    study=2, site=7, type='PSV', template='B_PSV', visit_type='ON_SITE', visit_date='2026-07-08',
    attendees=attendees(7, ['Nadia Kovacs', 'Owen Gallagher', 'Isabel Moreno'], ['Emily Jang', 'Daniel Cho']),
    answers={
        'psv_cda': ('Y', '2026-05-20', 'The CDA was executed on 20 May 2026.'),
        'psv_recruit_goal': ('Y', 2, 'The site expects 2 subjects per month, mainly through referrals from three '
                                     'affiliated retina practices.'),
        'psv_other_board': ('Y', 'The protocol also requires review by the institutional scientific review committee '
                                 'and the Investigational Drug Service.'),
        'psv_sops': ('Y', 'The Investigational Drug Service follows institution-wide policies; a copy of its site '
                          'operations manual was provided.'),
        'psv_unblinded': ('N/A', 'The study is double-masked with identical bottles; no unblinded pharmacist is '
                                 'required.'),
        'psv_ip_proc': ('Y', 'The Investigational Drug Service uses its own electronic accountability system; sponsor '
                             'logs will not be used. The sponsor accepted this approach.'),
        'psv_recommend': ('Y', 'An academic site with strong referral networks and pharmacy infrastructure. '
                               'Recommended.', 'Agree.'),
    },
    actions=[AI('b7_psvq', '2026-07-08', 'Provide answers to the protocol questions raised at the PSV.', None, 'KCRN')],
    events=approved_flow(EMILY, DANIEL, '2026-07-09T09:00:00', '2026-07-14T16:10:00',
                         '2026-07-16T09:30:00', '2026-07-17T10:20:00'),
)

report(
    study=2, site=7, type='SIV', template='B_SIV', visit_type='ON_SITE', visit_date='2026-09-15',
    location='Meridian Eye Institute, Clinical Research Office (1900 Founders Hall Drive, Columbus, OH 43210); '
             'Investigational Drug Service joined remotely via Teams',
    attendees=attendees(7, ['Nadia Kovacs', 'Owen Gallagher', 'Isabel Moreno', 'Derek Huang'],
                        ['Olivia Seo', 'Daniel Cho', 'Hana Ryu', 'Emily Jang'], 2, ['Hyunwoo Jeon', 'Mina Song'],
                        remote=['Derek Huang', 'Olivia Seo', 'Hana Ryu']),
    answers={
        'siv_irb': ('Y', '2026-08-11',
            'At the SIV, Protocol v2.0 and its ICF were IRB-approved.\n\n'
            'Protocol Amendment v3.0 had been submitted to the central IRB before the SIV and was still under review. '
            'Its key changes were presented. Screening under v3.0 may not begin until all approvals and site '
            'implementation requirements are complete.'),
        'siv_pending': ('Y', 'Central IRB approval of Amendment v3.0 and updated documents, followed by local IRB '
                             'approval, execution of the Amendment v3.0 contract amendment, and finalization of the BCVA '
                             'refraction worksheet were still pending, which delayed the start of screening.'),
        'siv_objectives': ('Y', 'All objectives, endpoints, and design were reviewed during the SIV presentation; the '
                                'study team raised no issues.'),
        'siv_ie': ('Y',
            'The Monitor reviewed the eligibility criteria with the Investigator and study team.\n\n'
            'The sponsor asked about inclusion criterion #3 and whether eye-health supplements should be kept stable. '
            "The Investigator confirmed that, where clinically appropriate, each subject's existing supplement regimen "
            'would stay unchanged to minimize variability, with changes made only if needed for safety.\n\n'
            'The Investigator asked whether cannabis use would exclude a subject under exclusion criterion #11. The '
            'KCRN team noted this had been discussed with the sponsor during the amendment and the requirement would '
            'stay as written for now.'),
        'siv_soa': ('Y',
            'The Schedule of Activities and all procedures were reviewed; no significant issues were raised. The site '
            'asked whether a certified ETDRS light box would be provided. The Monitor confirmed KCRN would arrange a '
            'loaner unit before screening.\n\n'
            '*Post-visit note (17 Sep 2026): Cedar Valley Eye Associates confirmed a spare light box can be shipped to '
            'Meridian. Tracking will be shared once available.'),
        'siv_conmed': ('Y', 'The Monitor stressed reviewing all prescription medications, OTC products, supplements, '
                            'and recreational substances at screening and every visit, and contacting KCRN before '
                            'starting any potentially prohibited medication. No questions were raised.'),
        'siv_icf': ('Y', 'The site had no issues with obtaining consent before any study assessment.'),
        'siv_essential': ('N', 'The Monitor could not review the essential documents before the SIV. All regulatory '
                               'documents were requested by email and will be confirmed at the next visit.'),
        'siv_enroll_rate': ('Y', 'No changes since the PSV. The Investigator will contact two referring practices to '
                                 'confirm interest from potential candidates.'),
        'siv_recruit_problem': ('Y',
            'The Investigator described one strongly interested patient with significant cardiovascular history and '
            'recent hospitalizations, and asked whether the FFA procedure would be feasible for this patient. These '
            'points were not considered significant barriers to recruitment at this time.\n\n'
            'The Investigator also noted that cannabis use, including medical use, is increasingly common and could '
            'limit recruitment. The team agreed there is no significant impact for now and will raise it with the '
            'sponsor if it becomes a problem.'),
        'siv_retention': ('Y', 'The site acknowledged the long Day 1 and Week 4 visits due to intensive PK sampling but '
                               'confirmed they are feasible. No retention challenges were identified.'),
        'siv_mon_freq': ('Y', "The site asked for about one month's notice for clinic visits and 4–6 weeks' notice for "
                              'pharmacy visits. Where possible, the next visit will be scheduled during the current one.'),
        'siv_source_access': ('Y', 'Clinical documentation is in the EMR. Study source documents will be printed and '
                                   'filed in subject binders; any other EMR information will be reviewed over the '
                                   'shoulder with the coordinator.'),
        'siv_data_entry': ('Y', 'The site had no concerns about entering data and resolving queries within 3–5 '
                                'business days.'),
        'siv_ae_def': ('Y', 'AE/SAE definitions, severity, and causality were reviewed, including the difference '
                            'between clinically significant findings to report as AEs and abnormal findings reflecting '
                            "the subject's underlying condition, which may be recorded as medical history."),
        'siv_sae': ('Y', 'The SAE and pregnancy reporting guidelines were sent before the SIV. SAEs must be reported '
                         'to KCRN Safety within 24 hours of awareness, without waiting for complete documentation.'),
        'siv_safety_lab': ('Y', 'No issues or concerns were raised.'),
        'siv_pk': ('Y', 'PK collection, processing, and shipping were reviewed, with emphasis on the intensive sampling '
                        'at Day 1 and Week 4. The site confirmed the procedures are feasible. PK kits and labels were '
                        'expected the same week.\n\n'
                        '*Post-visit note (21 Sep 2026): PK kits and labels were delivered on 18 Sep 2026, and the '
                        "signed packing list was returned on 21 Sep 2026. Re-orders need at least 2 weeks' notice."),
        'siv_ip': ('Y', 'IP handling, storage, accountability, shipping, and re-supply were reviewed. The site should '
                        'request re-supply at least one month in advance. The initial IP shipment was being arranged.\n\n'
                        '*Post-visit note (21 Sep 2026): The pharmacy was told the IP will arrive on 29 Sep 2026, and '
                        'tracking was shared.'),
        'siv_ip_admin': ('Y', 'IP will be dispensed to subjects by kit, and only unused IP will be returned, as agreed '
                              'with the sponsor. The pharmacy proposed dispensing each kit in an insulated pouch with a '
                              'cold pack for the trip home; the pouch will be confirmed before use.\n\n'
                              '*Post-visit note (23 Sep 2026): The pharmacy sent a photo of the proposed pouch. Final '
                              'selection is pending KCRN/sponsor confirmation.'),
        'siv_ip_other': ('N', 'No other questions or concerns were raised.'),
        'siv_edc_train': ('Y', 'Site staff were trained on the EDC and eDiary systems during the SIV. Further training '
                               'and access will be provided before the first screening.'),
        'siv_ediary': ('Y', 'The site had no concerns about the eDiary but noted some subjects may not have a '
                            'smartphone. A paper diary is available as a backup, and the site will tell KCRN if a '
                            'subject has no suitable device.'),
        'siv_isf': ('Y', 'The Monitor brought the ISF binder; completeness will be confirmed at the first monitoring '
                         'visit. Regulatory documents will be sent by email as they become available.'),
        'siv_doa': ('N', 'The DoA log has been prepared but is waiting for signatures. The coordinator will send the '
                         'signed log to KCRN.'),
        'siv_missing_docs': ('N', 'Requested for confirmation at the first IMV:\n'
                                  '• FDA 1572\n'
                                  '• Delegation of Authority log\n'
                                  '• SIV attendance log\n'
                                  '• Site visit log\n'
                                  '• Protocol v2.0 and v3.0 signature pages\n'
                                  "• PI's and Sub-I's CV, medical license, GCP certificate, and financial disclosure\n\n"
                                  '*Post-visit note (22 Sep 2026): Everything was received except the Sub-I CV and '
                                  'financial disclosure, the DoA log, and the SIV attendance log.'),
        'siv_supplies': ('N', 'Still pending after the SIV:\n'
                              '• Photo of the IP transport pouch from the pharmacy\n'
                              '• Paper subject diaries\n'
                              '• Finalized BCVA refraction worksheet\n'
                              '• eCRF Completion Guidelines'),
    },
    additional='Attachments:\n• Meridian University Investigational Drug Service — Site Operations Manual, v5, 12 Mar 2025',
    actions=[
        AI('b7_psvq', interim='Jul 21: Answers provided to the site.', status='RESOLVED', resolved='2026-07-21'),
        AI('b7_regdocs', '2026-09-15', 'Provide all essential regulatory documents.', None, 'Site'),
        AI('b7_lightbox', '2026-09-15', 'Confirm receipt of the ETDRS light box shipped from Cedar Valley.', None, 'Site'),
        AI('b7_pouch', '2026-09-15', 'Confirm the IP transport pouch.', None, 'KCRN'),
        AI('b7_edc', '2026-09-15', 'Complete the EDC training log for EDC access.', None, 'Site'),
        AI('b7_bcva_ws', '2026-09-15', 'Provide the finalized BCVA refraction worksheet.', None, 'KCRN'),
        AI('b7_ip_receipt', '2026-09-15', 'Provide receipt confirmation for the initial IP shipment.', None,
           'Site Pharmacy'),
    ],
    # PM 리뷰를 마치고 PD 를 기다리는 중 — PD(pm5) 로 승인·Send back 을 확인할 수 있는 예시
    events=[('CREATED', '2026-09-16T09:20:00', EMILY, None),
            ('SUBMITTED', '2026-09-23T17:58:00', EMILY, None),
            ('REVIEW_STARTED', '2026-09-25T10:30:00', DANIEL, None),
            ('SENT_TO_PD', '2026-09-28T11:55:00', DANIEL, None)],
)

# ===== Study 3 (DX-415, atopic dermatitis) — SITE-005 Summit Dermatology =====
report(
    study=3, site=5, type='PSV', template='C_PSV', visit_type='ON_SITE', visit_date='2025-01-21',
    attendees=attendees(5, ['Victor Lang', 'Jessica Poole', 'Rina Castillo'], ['Sarah Baek', 'Rachel Yoo']),
    answers={
        'psv_cda': ('Y', '2024-12-09', 'The CDA was executed on 9 Dec 2024.'),
        'psv_recruit_goal': ('Y', 2, 'The site expects 1–2 randomizations per month.'),
        'psv_database': ('Y', 'The practice follows about 900 adults with atopic dermatitis, around a third of them '
                              'moderate to severe.'),
        'psv_ie_concern': ('Y', 'The washout for systemic immunosuppressants (exclusion #1) may lead some patients to '
                                'decline participation.'),
        'psv_equipment': ('N', 'TEWL and skin hydration devices will be provided by KCRN; the site has a '
                               'temperature-controlled room for the measurements.'),
        'psv_unblinded': ('Y', 'An unblinded pharmacist will prepare the injections; the blinded team will not have '
                               'access to the preparation area.'),
        'psv_recommend': ('Y', 'Experienced dermatology research site with a suitable patient population. Recommended.',
                          'Agree.'),
    },
    events=approved_flow(SARAH, RACHEL, '2025-01-22T09:10:00', '2025-01-27T16:00:00',
                         '2025-01-29T10:00:00', '2025-01-30T14:30:00'),
)

report(
    study=3, site=5, type='SIV', template='C_SIV', visit_type='ON_SITE', visit_date='2025-03-11',
    attendees=attendees(5, ['Victor Lang', 'Jessica Poole', 'Rina Castillo'], ['Sarah Baek', 'Rachel Yoo'],
                        3, ['Paul Brennan'], remote=['Paul Brennan']),
    answers={
        'siv_irb': ('Y', '2025-02-18', 'Protocol v1.0 and the ICF were approved by the central IRB on 18 Feb 2025.'),
        'siv_soa': ('Y', 'Visit procedures were reviewed, including EASI and IGA scoring, TEWL and skin hydration '
                         'measurements, and serial PK sampling after dosing.'),
        'siv_ip_admin': ('Y', 'DX-415 is given by subcutaneous injection, prepared by the unblinded pharmacist and '
                              'administered by blinded staff. Preparation logs stay in the unblinded binder.'),
        'siv_ediary': ('N', 'Subjects will use a paper itch diary; no eDiary concerns.'),
        'siv_supplies': ('Y', 'TEWL/skin hydration device, study laptop, emollient, lab kits, and paper diaries were '
                              'delivered before the SIV.'),
    },
    events=approved_flow(SARAH, RACHEL, '2025-03-12T09:00:00', '2025-03-17T15:20:00',
                         '2025-03-19T10:45:00', '2025-03-20T11:30:00'),
)

report(
    study=3, site=5, type='IMV', template='C_IMV', visit_type='ON_SITE', visit_date='2025-06-17',
    attendees=attendees(5, ['Victor Lang', 'Jessica Poole'], ['Sarah Baek']),
    answers={
        'subject_status': status_counts(5, 2, 3, 3, 0, 0,
            details={'Screen Failed': '05-002 and 05-004 screen-failed (Inc #8).'}),
        'imv_new_icf': ('Y', '05-001 to 05-005 signed ICF v1.0.'),
        'imv_pd': ('Y', '05-003: Day 8 TEWL measured after only a 10-minute acclimatization (15 required). Reported on '
                        'the PD log.'),
        'imv_supplies': ('Y', 'Emollient and lab kits are sufficient through the next visit.'),
        'imv_ip_acc': ('N/A', 'IP accountability is reviewed by the KCRN unblinded monitor.'),
        'imv_next_visit': ('Y', '2025-09-16', None),
    },
    actions=[AI('c5_tewl', '2025-06-17', 'Retrain staff on the TEWL acclimatization requirement.',
                'Jun 20: Retraining documented on the training log.', 'Site', 'RESOLVED', '2025-06-20')],
    events=approved_flow(SARAH, RACHEL, '2025-06-18T09:30:00', '2025-06-23T17:10:00',
                         '2025-06-25T10:00:00', '2025-06-26T15:00:00'),
)

report(
    study=3, site=5, type='IMV', template='C_IMV', visit_type='ON_SITE', visit_date='2025-11-18',
    attendees=attendees(5, ['Victor Lang', 'Jessica Poole'], ['Sarah Baek']),
    answers={
        'subject_status': status_counts(11, 4, 7, 2, 4, 1,
            '05-001 early-terminated (withdrew consent, ET visit 24 Jul 2025). 05-007 and 05-008 screen-failed (Exc #1).'),
        'imv_new_icf': ('Y', '05-006 to 05-011 signed ICF v1.1.'),
        'imv_retention': ('Y', 'One early termination (05-001, withdrew consent for personal reasons); no other '
                               'retention concerns.'),
        'imv_safety_review': ('Y', 'Eight mild AEs (injection-site erythema ×5, headache ×2, nasopharyngitis) were '
                                   'verified; all resolved.'),
        'imv_ip_acc': ('N/A', 'IP accountability is reviewed by the KCRN unblinded monitor.'),
        'imv_next_visit': ('Y', '2026-02-17', None),
    },
    events=approved_flow(SARAH, RACHEL, '2025-11-19T09:00:00', '2025-11-24T18:40:00',
                         '2025-11-26T10:20:00', '2025-11-28T09:50:00'),
)

report(
    study=3, site=5, type='COV', template='C_COV', visit_type='ON_SITE', visit_date='2026-04-14',
    attendees=attendees(5, ['Victor Lang', 'Jessica Poole'], ['Sarah Baek'], remote=['Victor Lang']),
    answers={
        'subject_status': status_counts(13, 5, 8, 0, 7, 1,
            'Screen failures: 05-007, 05-008, 05-013 (Exc #1); 05-002, 05-004 (Inc #8). Early termination: 05-001 '
            '(ET visit 24 Jul 2025). The last subject completed Visit 8 on 17 Feb 2026.'),
        'cov_plan': ('N', 'The monitoring plan specifies that the COV takes place after the overall database lock. Only '
                          'the SAD portion has been locked, and the MAD portion is ongoing at other sites. Based on the '
                          "sponsor's decision and site-specific circumstances, this site was closed before the overall "
                          'lock. There have been no active subjects since 17 Feb 2026 and no further enrollment is '
                          'planned.'),
        'cov_icf': ('Y', 'All subject binders, including original signed ICFs for every applicable version, were '
                         'available, and no errors were found.'),
        'cov_source': ('Y', 'All source documents and corresponding eCRF data were reviewed and found complete.'),
        'cov_sdv': ('Y', 'All data were verified against source, and all queries were resolved before the COV.'),
        'cov_pd': ('Y', 'The Monitor reviewed the PD logs in full and collected the final versions for the eTMF.'),
        'cov_dblock': ('N', '2026-04-20',
                       'The overall study database lock has not occurred. The SAD portion was locked on 10 Mar 2026. '
                       'After reconciliation with the site, site-specific data were confirmed clean and locked by KCRN '
                       'Data Management on 20 Apr 2026. The MAD portion is ongoing at other sites, with lock planned '
                       'for October.'),
        'cov_pi_signoff': ('Y', 'The PI signed off on all study data (SAD and MAD) on 22 Apr 2026.'),
        'cov_ae_recon': ('Y', 'The Investigator reviewed and fully reconciled all AEs and reported them per the '
                              'protocol and IRB requirements. No SAEs were reported at this site.'),
        'cov_unresolved': ('N', 'All AEs resolved or recovered; no further follow-up is required.'),
        'cov_pi_remind': ('Y', 'The Investigator was reminded of these responsibilities. No ongoing AEs, SAEs, or '
                               'safety events required follow-up.'),
        'cov_isf': ('Y', 'The ISF was reviewed in full. The training record for Lab Manual v2.0 was not available at '
                         'the visit and was requested.\n\n'
                         '*Post-visit note (19 May 2026): Training record for Lab Manual v2.0 received.'),
        'cov_doa': ('Y', 'The final DoA log was reviewed with no issues.'),
        'cov_retention': ('Y', 'All study records are packed in labeled, tape-sealed boxes and will be stored on site '
                               'until the sponsor requests otherwise. Records will be kept for at least 15 years per '
                               'applicable requirements, and the sponsor will be notified in writing before any '
                               'destruction. The PI will manage the files; an NTF on record retention was collected.\n\n'
                               'Storage location: Summit Dermatology Research, Records Room, 3901 Ridgecrest Road, '
                               'Suite B02, Fayetteville, AR 72703'),
        'cov_irb_close': ('Y', '2026-03-30', 'The site submitted the IRB site closure report on 24 Mar 2026 and '
                                             'received the IRB close-out notice on 30 Mar 2026.'),
        'cov_publication': ('Y', 'The Investigator acknowledged the publication policy.'),
        'cov_supplies': ('Y', 'a) Central lab kits — destroyed 14 Apr 2026\n'
                              'b) Emollient — destroyed 14 Apr 2026\n'
                              'c) Blank subject diaries — destroyed 14 Apr 2026\n'
                              'd) TEWL/skin hydration device and probes — shipped to KCRN 18 Mar 2026\n'
                              'e) Study laptop — shipped to KCRN 18 Mar 2026\n'
                              "Destruction followed the site's SOP; documentation was collected for the eTMF."),
        'cov_access': ('Y', 'EDC and central lab portal access was revoked for all site staff.'),
        'cov_ip_final': ('N', 'Because the MAD portion remains blinded, the blinded Monitor could not review the IP '
                              'accountability or preparation logs. The site confirmed no IP remains on site. The '
                              "site's unblinded staff will send the final IP logs to the KCRN unblinded monitor only; "
                              'they will be filed in the eTMF after the overall database lock.'),
        'cov_ip_dispo': ('Y', 'See the previous item.'),
        'cov_audit_notify': ('Y', 'The Investigator and coordinator understood; no concerns were raised.'),
        'cov_docs': ('Y', 'Collected during and after the COV:\n'
                          '• Final site visit log\n'
                          '• Final DoA log\n'
                          '• ICF log\n'
                          '• Final screening and enrollment log\n'
                          '• NTFs: destruction of lab kits and study supplies; record retention\n'
                          '• Final subject logs (MH, AE, CM, PD)\n\n'
                          '*Post-visit note (2 Jun 2026): Received the Lab Manual v2.0 training record, an NTF on the '
                          "unblinded staff's pharmacy manual v2.2/v3.0 training, temperature records (Jan–Mar 2026), "
                          'and the updated PD log for 05-006.'),
        'cov_payments': ('N', '*Post-visit note (5 Jun 2026): KCRN Accounting and the site are reconciling final '
                              'subject costs. The final invoice will be requested once reconciliation is complete.'),
        'cov_review': ('Y', 'Outstanding items were reviewed with the Investigator and coordinator, who agreed to close '
                            'them as soon as possible.'),
    },
    actions=[
        AI('c5_covdocs', '2026-04-14', 'Provide the pending COV documents.',
           'Apr 17: Some documents received.\nMay 19: More documents received.\nJun 2: All COV documents received.',
           'Site', 'RESOLVED', '2026-06-02'),
        AI('c5_ipdocs', '2026-04-14', 'Provide the final IP documents to the KCRN unblinded monitor.',
           'May 26: Final IP preparation log received.\nJun 4: Final IP inventory log and used-vial destruction '
           'records received.', 'Site', 'RESOLVED', '2026-06-04'),
    ],
    events=approved_flow(SARAH, RACHEL, '2026-04-15T09:30:00', '2026-06-05T17:55:00',
                         '2026-06-08T09:30:00', '2026-06-08T11:17:00'),
)

# ===== Study 3 — SITE-006 Bayside Skin & Allergy =====
report(
    study=3, site=6, type='PSV', template='C_PSV', visit_type='REMOTE', visit_date='2025-02-04',
    location='Video conference (Microsoft Teams)',
    attendees=attendees(6, ['Amelia Ward', 'Carlos Mendes'], ['Jason Lim', 'Rachel Yoo']),
    answers={
        'psv_access': ('N/A', 'The visit was remote; the site provided a video walkthrough of its exam rooms, pharmacy, '
                              'and sample processing area.'),
        'psv_cda': ('Y', '2025-01-10', 'The CDA was executed on 10 Jan 2025.'),
        'psv_recruit_goal': ('Y', 2, None),
        'psv_unblinded': ('Y', 'A contract pharmacist will serve as the unblinded preparer; a back-up pharmacist will be '
                               'trained.'),
        'psv_recommend': ('Y', 'Adequate experience and facilities. Recommended.', 'Agree.'),
    },
    events=approved_flow(JASON, RACHEL, '2025-02-05T10:00:00', '2025-02-10T15:30:00',
                         '2025-02-12T09:20:00', '2025-02-13T10:40:00'),
)

report(
    study=3, site=6, type='SIV', template='C_SIV', visit_type='ON_SITE', visit_date='2025-03-25',
    attendees=attendees(6, ['Amelia Ward', 'Carlos Mendes', 'Hye-jin Ahn'], ['Jason Lim', 'Olivia Seo']),
    answers={
        'siv_irb': ('Y', '2025-02-18', 'Protocol v1.0 and the ICF were approved by the central IRB on 18 Feb 2025.'),
        'siv_ip_admin': ('Y', 'The contract pharmacist will prepare injections in a separate room; blinded staff will '
                              'administer them.'),
        'siv_ediary': ('N', 'Paper itch diaries will be used.'),
        'siv_doa': ('N', 'The back-up unblinded pharmacist had not yet signed the DoA log.'),
    },
    actions=[AI('c6_doa', '2025-03-25', 'Add the back-up unblinded pharmacist to the DoA log.',
                'Apr 1: Updated DoA log received.', 'Site', 'RESOLVED', '2025-04-01')],
    events=approved_flow(JASON, RACHEL, '2025-03-26T09:00:00', '2025-03-31T16:00:00',
                         '2025-04-02T10:10:00', '2025-04-03T09:30:00'),
)

report(
    study=3, site=6, type='IMV', template='C_IMV', visit_type='ON_SITE', visit_date='2025-07-22',
    attendees=attendees(6, ['Amelia Ward', 'Carlos Mendes'], ['Jason Lim']),
    answers={
        'subject_status': status_counts(4, 1, 3, 3, 0, 0,
            details={'Screen Failed': '06-002 screen-failed (Inc #8).'}),
        'imv_new_icf': ('Y', '06-001 to 06-004 signed ICF v1.0.'),
        'imv_queries': ('Y', 'Seven queries on EASI sub-scores; the site will resolve them within 5 business days.'),
        'imv_ip_acc': ('N/A', 'IP accountability is reviewed by the KCRN unblinded monitor.'),
        'imv_next_visit': ('Y', '2025-10-21', None),
    },
    actions=[AI('c6_queries', '2025-07-22', 'Resolve EASI sub-score queries.', 'Jul 29: All queries closed.',
                'Site', 'RESOLVED', '2025-07-29')],
    events=approved_flow(JASON, RACHEL, '2025-07-23T09:40:00', '2025-07-28T17:00:00',
                         '2025-07-31T10:00:00', '2025-08-01T13:20:00'),
)

report(
    study=3, site=6, type='IMV', template='C_IMV', visit_type='ON_SITE', visit_date='2026-02-10',
    attendees=attendees(6, ['Amelia Ward', 'Carlos Mendes'], ['Jason Lim']),
    answers={
        'subject_status': status_counts(7, 2, 5, 1, 4, 0,
            details={'Screen Failed': '06-002 and 06-006 screen-failed (Inc #8).'}),
        'imv_new_icf': ('Y', '06-005 to 06-007 signed ICF v1.1.'),
        'imv_safety_review': ('Y', 'Four mild AEs (injection-site pruritus ×3, upper respiratory infection) were '
                                   'verified; all resolved.'),
        'imv_ip_acc': ('N/A', 'IP accountability is reviewed by the KCRN unblinded monitor.'),
        'imv_next_visit': ('Y', '2026-05-12', None),
    },
    events=[('CREATED', '2026-02-11T09:00:00', JASON, None),
            ('SUBMITTED', '2026-02-16T17:30:00', JASON, None),
            ('REVIEW_STARTED', '2026-02-18T09:50:00', RACHEL, None),
            ('REVISION_REQUESTED', '2026-02-18T10:30:00', RACHEL,
             'Please list the screen-failure reasons in the subject status comments.'),
            ('RESUBMITTED', '2026-02-19T11:15:00', JASON, None),
            ('REVIEW_STARTED', '2026-02-20T09:00:00', RACHEL, None),
            ('SENT_TO_PD', '2026-02-20T09:25:00', RACHEL, None),
            ('APPROVED', '2026-02-20T15:10:00', PD, None)],
    snapshots={1: {'subject_status': status_counts(7, 2, 5, 1, 4, 0, None)}},
)

# 제출됨 — PM 리뷰 대기
report(
    study=3, site=6, type='COV', template='C_COV', visit_type='ON_SITE', visit_date='2026-09-29',
    attendees=attendees(6, ['Amelia Ward', 'Carlos Mendes'], ['Jason Lim']),
    answers={
        'subject_status': status_counts(7, 2, 5, 0, 5, 0,
            'Screen failures: 06-002, 06-006 (Inc #8). The last subject completed Visit 8 on 18 Jun 2026.'),
        'cov_plan': ('N', 'The COV took place before the overall database lock at the sponsor\'s request, because the '
                          'site has no active subjects and no further enrollment is planned.'),
        'cov_dblock': ('N', '2026-09-22', 'Site-specific data were locked by KCRN Data Management on 22 Sep 2026; the '
                                          'overall lock is planned for October.'),
        'cov_irb_close': ('Y', '2026-09-08', 'The IRB acknowledged the site closure report on 8 Sep 2026.'),
        'cov_isf': ('N', 'The Sub-Investigator\'s updated GCP certificate was missing from the ISF and was requested.'),
        'cov_ip_final': ('N', 'IP accountability will be reviewed by the KCRN unblinded monitor after the overall '
                              'database lock. The site confirmed no IP remains on site.'),
        'cov_retention': ('Y', 'Records will be stored by an off-site archive vendor contracted by the site for at '
                               'least 15 years; the vendor contact was collected for the eTMF.'),
    },
    actions=[AI('c6_gcp', '2026-09-29', "Provide the Sub-Investigator's updated GCP certificate.", None, 'Site'),
             AI('c6_ipdocs', '2026-09-29', 'Provide the final IP documents to the KCRN unblinded monitor.', None, 'Site')],
    events=[('CREATED', '2026-09-30T09:15:00', JASON, None), ('SUBMITTED', '2026-10-05T16:30:00', JASON, None)],
)


QUESTION_BANK = [
    # report_type, section_hint, label, answer_type, response, required
    (None, 'Study Oversight', 'Did you meet with the PI to discuss relevant progress/findings?', 'SINGLE_SELECT', 'Y,N,N/A', True),
    (None, 'Regulatory', 'Is the Site Staff Signature and Delegation of Authority Form complete and up to date?',
     'SINGLE_SELECT', 'Y,N,N/A', True),
    (None, 'Safety Reporting', 'Have any new SAEs been identified since the last visit?', 'SINGLE_SELECT', 'Y,N,N/A', True),
    ('PSV', 'Protocol and Study Procedures', 'Was a confidentiality agreement in place?', 'SINGLE_SELECT', 'Y,N,N/A', True),
    ('PSV', 'Recruitment', 'Expected enrollment (subjects/month)', 'NUMBER', None, False),
    ('PSV', 'Documents/Data Management/Monitoring', 'Source document type', 'MULTI_SELECT', 'Paper,EMR,eSource,Other', False),
    ('SIV', 'General Information', 'Date of IRB approval for the current protocol and ICF', 'DATE', None, False),
    ('SIV', 'Database', 'Were site staff trained on the EDC system and eDiary/ePRO system, as applicable?',
     'SINGLE_SELECT', 'Y,N,N/A', True),
    ('IMV', 'Informed Consent', 'Is there any newly signed Informed Consent since the last visit?', 'SINGLE_SELECT',
     'Y,N,N/A', True),
    ('IMV', 'Study Conduct and GCP Compliance', 'Have any protocol deviations been identified since the last visit?',
     'SINGLE_SELECT', 'Y,N,N/A', True),
    ('IMV', 'Investigational Product (IP) Management and Accountability', 'Was IP accountability performed during this visit?',
     'SINGLE_SELECT', 'Y,N,N/A', True),
    ('COV', 'Regulatory Review', 'Were the records retention requirements reviewed with the Investigator?',
     'SINGLE_SELECT', 'Y,N,N/A', True),
    ('COV', 'Investigational Product (IP) Management and Accountability',
     'Has all remaining IP been appropriately disposed of, returned, or transferred?', 'SINGLE_SELECT', 'Y,N,N/A', True),
]


# ── SQL emission ─────────────────────────────────────────────────────────────────
def sql(v):
    if v is None:
        return 'NULL'
    if isinstance(v, bool):
        return '1' if v else '0'
    if isinstance(v, int):
        return str(v)
    if isinstance(v, datetime):
        return "'" + (v + DB_DATETIME_SHIFT).strftime('%Y-%m-%d %H:%M:%S') + "'"
    if isinstance(v, date):
        return "'" + v.isoformat() + "'"
    s = str(v).replace('\\', '\\\\').replace("'", "''")
    return "'" + s + "'"


# ===== Study 2 — IP Monitoring Visit (IPMV) =====
# 사이트가 아니라 약국 방문 — 약국 하나가 여러 사이트의 IP 를 조제. 작성은 IP Monitor(Hannah), 리뷰는 PM → PD
IPMV_PHARMACY = SITE_NAME[10]
IPMV_LOCATION = IPMV_PHARMACY + ' – Sites 01, 02, 03\n' + SITE_ADDRESS[10]
IPMV_ATTENDEES = [(IPMV_PHARMACY, 'Lena Park', 'CPhT / Unblinded Pharmacy Technician', False)]
COMMENTS = '["Comments"]'

report(
    study=2, site=None, type='IPMV', template='B_IPMV', visit_type='ON_SITE', visit_date='2026-09-15',
    location=IPMV_LOCATION, attendees=IPMV_ATTENDEES,
    answers={
        'ipmv_snapshot': ([
            ('03-002', 'R001', 'X', 'X', 'X', 'V2 used vials were discarded by the lab.'),
            ('03-003', 'R002', 'X', 'X', 'X'),
            ('03-004', 'R003', 'X', 'X', 'X', 'Used vials V2 and V4 were discarded by the lab.\n'
                                              'The V3 box was damaged; the used vial was kept in the plastic bag.'),
            ('04-002', 'R004', 'X', 'N/A', 'N/A'),
            ('04-003', 'R005', 'X', 'N/A', 'N/A'),
            ('03-006', 'R006', 'X', 'N/A', 'N/A'),
            ('07-001', 'R007', 'N/A', 'N/A', 'N/A'),
        ],),
        'ipmv_records': ('Yes', COMMENTS, 'Since this was the first monitoring visit, the Monitor reviewed all '
                                          'available documents and confirmed that all records were complete and accurate.'),
        'ipmv_accountability': ('Yes', COMMENTS, 'Some used vials were discarded by the lab. However, reconciliation '
                                                 'confirmed correct IP preparation per the assigned randomization number.'),
        'ipmv_storage': ('Yes', COMMENTS, 'Minor, short-term excursions occurred during stocking and '
                                                     'restocking activities.'),
        'ipmv_handling': ('Yes', None, 'The Monitor reviewed the IP preparation records against the Master '
                                       'Randomization List and relevant documents, and found no issues.'),
        'ipmv_blinding': ('Yes',),
        'ipmv_filing': ('Yes',),
        'ipmv_overall': (None, 'The pharmacy recommended using coated labels for future vials. Before compounding, '
                               'the cleanroom is wiped with alcohol, which may cause the label to fade.\n\n'
                               'Although the pharmacy was instructed to retain only the DP-A vial after compounding, '
                               'other used vials and boxes were also retained. This will be followed up with the '
                               'pharmacy and re-reviewed at the next visit.'),
    },
    actions=[
        AI('ipmv1_temp', '2026-09-15', 'Confirm the details and circumstances of the storage temperature excursion, '
                                       'including how it was managed, and assess whether it had any impact on the IP.',
           None, 'Site', question='ipmv_storage'),
        AI('ipmv1_retain', '2026-09-15', 'Reinstruct the pharmacy that only the DP-A vial should be retained after '
                                         'IP compounding, labeled with the IP lot number; all other used vials and '
                                         'boxes should be discarded.', None, 'KCRN'),
    ],
    events=approved_flow(HANNAH, DANIEL, '2026-09-16T09:00:00', '2026-09-23T16:06:00',
                         '2026-09-24T08:40:00', '2026-09-24T10:11:00'),
)

# 작성 중 — Snapshot 만 채운 초안 (IP Monitor 가 이어서 작성)
report(
    study=2, site=None, type='IPMV', template='B_IPMV', visit_type='ON_SITE', visit_date='2026-11-12',
    location=IPMV_LOCATION, attendees=IPMV_ATTENDEES,
    only=['ipmv_snapshot'],
    answers={
        'ipmv_snapshot': ([
            ('03-002', 'R001', 'X', 'X', 'X'),
            ('04-002', 'R004', 'X', 'X', 'N/A'),
            ('07-001', 'R007', 'X', 'N/A', 'N/A', 'First dose prepared on 3 Nov 2026.'),
        ],),
    },
    events=[('CREATED', '2026-11-13T09:30:00', HANNAH, None)],
    draft_saved='2026-11-13T11:05:00',
)

class Table:
    def __init__(self, name, cols):
        self.name, self.cols, self.rows = name, cols, []

    def add(self, *values):
        assert len(values) == len(self.cols), (self.name, values)
        self.rows.append(values)

    def render(self):
        if not self.rows:
            return ''
        head = 'INSERT INTO `%s` (%s) VALUES\n' % (self.name, ', '.join('`%s`' % c for c in self.cols))
        body = ',\n'.join('  (' + ', '.join(sql(v) for v in r) + ')' for r in self.rows)
        return head + body + ';\n'


STATUS_AFTER = {
    'CREATED': (None, 'DRAFT'), 'SUBMITTED': ('DRAFT', 'SUBMITTED'), 'REVIEW_STARTED': ('SUBMITTED', 'IN_REVIEW'),
    'REVISION_REQUESTED': ('IN_REVIEW', 'REVISION_REQUESTED'), 'RESUBMITTED': ('REVISION_REQUESTED', 'SUBMITTED'),
    'SENT_TO_PD': ('IN_REVIEW', 'PD_REVIEW'), 'APPROVED': ('PD_REVIEW', 'APPROVED'), 'EDITED': (None, None),
}


def validate(ftype, response, value):
    if value is None:
        return None
    if ftype == 'SINGLE_SELECT':
        assert value in response.split(','), (value, response)
    elif ftype == 'MULTI_SELECT':
        assert set(json.loads(value)) <= set(response.split(',')), (value, response)
    elif ftype == 'DATE':
        date.fromisoformat(value)
    elif ftype == 'NUMBER':
        value = str(int(value))
    elif ftype == 'TABLE':
        # 행은 열 순서대로의 튜플 — 앱이 저장하는 모양({"c1": …})으로, 빈 칸은 뺌
        columns = response
        rows = []
        for row in value:
            assert len(row) <= len(columns), row
            cells = {c['key']: v for c, v in zip(columns, row) if v not in (None, '')}
            for c in columns:
                if c['key'] in cells and c['type'] == 'SELECT':
                    assert cells[c['key']] in c['choices'], (cells[c['key']], c)
            if cells:
                rows.append(cells)
        value = json.dumps(rows, ensure_ascii=False, separators=(',', ':')) if rows else None
    return value


def build():
    user = Table('user', ['id', 'name', 'email', 'password_hash', 'role', 'job_title', 'is_active',
                          'create_dttm', 'create_user_id'])
    for uid, name, email, role, title in USERS:
        user.add(uid, name, email, PASSWORD_HASH, role, title, True, USERS_CREATED, None if uid == ADMIN else ADMIN)

    study = Table('study', ['id', 'protocol_no', 'title', 'sponsor', 'project_cd', 'drug', 'indication', 'study_population',
                            'comments', 'status', 'ip_monitor_id', 'create_dttm', 'create_user_id'])
    for s in STUDIES:
        study.add(s['id'], s['protocol_no'], s['title'], s['sponsor'], s['project_cd'], s['drug'], s['indication'], s['population'],
                  s['comments'], 'active', IP_MONITORS.get(s['id']), s['created'], ADMIN)

    site = Table('site', ['id', 'site_name', 'site_address', 'is_pharmacy', 'stage', 'status', 'create_dttm',
                          'create_user_id'])
    for sid, name, addr, stage, created in SITES:
        site.add(sid, name, addr, sid in PHARMACIES, stage, 'active', t(created), ADMIN)

    member = Table('study_member', ['id', 'study_id', 'user_id', 'role', 'is_pd', 'create_dttm', 'create_user_id'])
    for i, (st, uid, role, created) in enumerate(STUDY_MEMBERS, 1):
        member.add(i, st, uid, role, uid == PD, t(created), ADMIN)

    study_site = Table('study_site', ['id', 'study_id', 'site_id', 'site_no', 'assigned_cra_id', 'pi_name',
                                      'crc_name', 'crc_phone', 'crc_email', 'pharmacy_id', 'create_dttm',
                                      'create_user_id'])
    # 사이트 번호는 스터디마다 01 부터 사이트 id 순.
    # CANDIDATE_SITES (PSV 단계)는 번호 없이 둠
    site_no = {}
    for st in sorted({st for st, *_ in STUDY_SITES}):
        sids = sorted(sid for s_st, sid, *_ in STUDY_SITES
                      if s_st == st and (s_st, sid) not in CANDIDATE_SITES)
        site_no.update({(st, sid): f'{n:02d}' for n, sid in enumerate(sids, 1)})
    for i, (st, sid, cra, pi, crc, phone, email, created) in enumerate(STUDY_SITES, 1):
        study_site.add(i, st, sid, site_no.get((st, sid)), cra, pi, crc, phone, email,
                       SITE_PHARMACY.get((st, sid)), t(created), ADMIN)

    # ── templates
    template = Table('report_template', ['id', 'study_id', 'report_type', 'version_no', 'nickname', 'is_active',
                                         'header_config', 'create_dttm', 'update_dttm', 'create_user_id',
                                         'update_user_id'])
    section = Table('template_section', ['id', 'template_id', 'section_title', 'order_index', 'create_dttm',
                                         'create_user_id'])
    question = Table('template_question', ['id', 'template_id', 'section_id', 'question_text', 'note', 'order_index',
                                           'is_deleted', 'create_dttm', 'create_user_id'])
    field = Table('template_question_field', ['id', 'question_id', 'field_label', 'answer_type', 'response',
                                              'table_columns', 'order_index', 'is_required', 'is_deleted',
                                              'create_dttm', 'create_user_id'])
    template_ids, template_fields, template_questions = {}, {}, {}
    sec_id = q_id = f_id = 0
    for tid, (key, st, rtype, ver, active, nickname, created, creator, header, sections) in enumerate(TEMPLATES, 1):
        created = t(created)
        template.add(tid, st, rtype, ver, nickname, active, header, created, created, creator, creator)
        template_ids[key] = tid
        fields_by_q = template_fields[key] = {}
        q_ids = template_questions[key] = {}
        q_order = 0
        for s_order, (title, questions) in enumerate(sections, 1):
            # title None = 제목 없는 섹션 — 제목 줄 없이 질문만 나옴 (에디터의 "No section")
            sec_id += 1
            section.add(sec_id, tid, title or '', s_order, created, creator)
            for qkey, text, fields in questions:
                q_id += 1
                q_order += 1
                question.add(q_id, tid, sec_id, text, QUESTION_NOTES.get(qkey), q_order, False, created, creator)
                fields_by_q[qkey] = []
                q_ids[qkey] = q_id
                for f_order, (ftype, label, response, required, *rest) in enumerate(fields):
                    f_id += 1
                    columns = rest[0] if rest else None
                    field.add(f_id, q_id, label, ftype, response,
                              json.dumps(columns, ensure_ascii=False, separators=(',', ':')) if columns else None,
                              f_order, required, False, created, creator)
                    # 표는 선택지 대신 열 정의로 검사
                    fields_by_q[qkey].append((f_id, ftype, columns if ftype == 'TABLE' else response))

    # ── reports
    rpt = Table('report', ['id', 'study_id', 'site_id', 'cra_id', 'co_monitor_id', 'report_type', 'template_id',
                           'version_no', 'visit_type', 'status', 'visit_date', 'visit_end_date', 'visit_location',
                           'additional_comments', 'approved_by', 'reviewer_id', 'submitted_at', 'approved_at',
                           'create_dttm',
                           'update_dttm', 'create_user_id', 'update_user_id'])
    answer = Table('report_answer', ['id', 'report_id', 'field_id', 'value', 'create_dttm', 'update_dttm',
                                     'create_user_id'])
    attendee = Table('report_attendee', ['id', 'report_id', 'organization', 'name', 'title', 'is_remote',
                                         'create_dttm', 'create_user_id'])
    history = Table('report_history', ['id', 'report_id', 'actor_id', 'action', 'from_status', 'to_status',
                                       'comment_text', 'create_dttm', 'create_user_id'])
    snapshot = Table('report_snapshot', ['id', 'report_id', 'seq', 'payload', 'create_dttm', 'create_user_id'])
    comment = Table('report_comment', ['id', 'report_id', 'author_id', 'content', 'is_deleted', 'create_dttm',
                                       'create_user_id'])
    report_item = Table('report_action_item', ['id', 'report_id', 'identified_date', 'description',
                                               'interim_description', 'assigned_to', 'status', 'resolved_date',
                                               'source_item_id', 'question_id', 'order_index', 'create_dttm',
                                               'create_user_id'])

    tracker = {}          # (study, site, key) -> dict
    tracker_order = []
    versions = {}
    ans_id = att_id = hist_id = snap_id = com_id = item_id = 0
    cra_of = {(st, sid): cra for st, sid, cra, *_ in STUDY_SITES}

    for rid, r in enumerate(REPORTS, 1):
        st, sid, rtype = r['study'], r['site'], r['type']
        tkey = r['template']
        assert TEMPLATES[template_ids[tkey] - 1][1] == st and TEMPLATES[template_ids[tkey] - 1][2] == rtype, tkey
        # IPMV 는 사이트가 없고 작성자는 스터디 IP Monitor
        cra = IP_MONITORS[st] if sid is None else cra_of[(st, sid)]
        # 앱과 같은 규칙 — 번호 없는 사이트는 PSV 만
        assert (st, sid) not in CANDIDATE_SITES or rtype == 'PSV', (st, sid, rtype)
        vkey = (st, sid, rtype)
        versions[vkey] = versions.get(vkey, 0) + 1
        assert rtype not in ('PSV', 'SIV') or versions[vkey] == 1, vkey

        # 이력 → 상태
        status = None
        submitted_at = approved_at = approved_by = reviewer = None
        last_actor, last_dt = None, None
        for action, when, actor, text in r['events']:
            when = t(when)
            frm, to = STATUS_AFTER[action]
            if frm is not None:
                assert status == frm, (rid, action, status)
            hist_id += 1
            history.add(hist_id, rid, actor, action, frm, to, text, when, actor)
            if to:
                status = to
            if action in ('SUBMITTED', 'RESUBMITTED'):
                submitted_at = when
            if action == 'APPROVED':
                approved_at, approved_by = when, actor
            if action == 'REVIEW_STARTED':
                reviewer = actor
            last_actor, last_dt = actor, when
        created = t(r['events'][0][1])
        if r.get('draft_saved'):
            last_dt = t(r['draft_saved'])

        location = r.get('location') or SITE_ADDRESS[sid]   # IPMV 는 location 필수
        rpt.add(rid, st, sid, cra, r.get('co_monitor'), rtype, template_ids[tkey], versions[vkey], r['visit_type'],
                status, d(r['visit_date']), d(r.get('visit_end_date')), location, r.get('additional'),
                approved_by, reviewer, submitted_at, approved_at, created, last_dt, cra, last_actor)

        # 답변 — 기본값 위에 리포트별 값을 덮음
        q_fields = template_fields[tkey]
        overrides = r.get('answers', {})
        for k in overrides:
            assert k in q_fields, (rid, k)

        def resolve(extra=None):
            merged = {k: v for k, v in DEFAULTS[rtype].items() if k in q_fields}
            merged.update(overrides)
            if extra:
                merged.update(extra)
            if r.get('only'):
                merged = {k: v for k, v in merged.items() if k in r['only']}
            values = {}
            for qkey, tup in merged.items():
                fields = q_fields[qkey]
                assert len(tup) <= len(fields), (rid, qkey)
                for (fid, ftype, response), v in zip(fields, tup):
                    v = validate(ftype, response, v)
                    if v is not None:
                        values[fid] = v
            return values

        answer_time = created.replace(hour=min(created.hour + 2, 23))
        current = resolve()
        for fid, v in sorted(current.items()):
            ans_id += 1
            answer.add(ans_id, rid, fid, v, answer_time, last_dt, cra)

        people = r['attendees']
        for org, name, title, is_remote in people:
            att_id += 1
            attendee.add(att_id, rid, org, name, title, is_remote, created, cra)

        # 조치 항목 — 처음 나온 key 는 트래커 항목을 새로 만듦
        report_items = []
        for order, it in enumerate(r.get('actions', [])):
            q_ref = template_questions[tkey][it['question']] if it['question'] else None
            if sid is None:
                # IPMV — 사이트 트래커가 없어 리포트 안에만 둠
                row = dict(identifiedDate=it['identified'], description=it['desc'], interimDescription=it['interim'],
                           assignedTo=it['assigned'], status=it['status'], resolvedDate=it['resolved'],
                           questionId=str(q_ref) if q_ref else None)
                report_items.append(row)
                item_id += 1
                report_item.add(item_id, rid, d(row['identifiedDate']), row['description'], row['interimDescription'],
                                row['assignedTo'], row['status'], d(row['resolvedDate']), None, q_ref, order,
                                created, cra)
                continue
            tk = (st, sid, it['key'])
            if tk not in tracker:
                assert it['identified'] and it['desc'], (rid, it['key'])
                tracker[tk] = dict(id=len(tracker) + 1, study=st, site=sid, identified=it['identified'],
                                   desc=it['desc'], assigned=it['assigned'], created=created, cra=cra)
                tracker_order.append(tk)
            src = tracker[tk]
            src.update(resolution=it['interim'], status=it['status'], resolved=it['resolved'], updated=last_dt)
            row = dict(identifiedDate=src['identified'], description=src['desc'], interimDescription=it['interim'],
                       assignedTo=src['assigned'], status=it['status'], resolvedDate=it['resolved'],
                       questionId=str(q_ref) if q_ref else None)
            report_items.append(row)
            item_id += 1
            report_item.add(item_id, rid, d(row['identifiedDate']), row['description'], row['interimDescription'],
                            row['assignedTo'], row['status'], d(row['resolvedDate']), src['id'], q_ref, order,
                            created, cra)

        # 제출 스냅샷 — 제출/재제출마다 1건. 그 시점 값이 지금과 달랐으면 snapshots 로 덮음
        seq = 0
        for action, when, actor, _ in r['events']:
            if action not in ('SUBMITTED', 'RESUBMITTED'):
                continue
            seq += 1
            values = resolve(r.get('snapshots', {}).get(seq))
            payload = {
                'header': {
                    'visitDate': r['visit_date'], 'visitEndDate': r.get('visit_end_date'),
                    'visitType': r['visit_type'], 'visitLocation': location,
                    'additionalComments': r.get('additional'),
                    'coMonitorName': USER_NAME[r['co_monitor']] if r.get('co_monitor') else None,
                },
                'answers': {str(fid): v for fid, v in sorted(values.items())},
                'attendees': [{'organization': o, 'name': n, 'title': ti, 'remote': rm}
                              for o, n, ti, rm in people],
                'actionItems': report_items,
            }
            snap_id += 1
            snapshot.add(snap_id, rid, seq, json.dumps(payload, ensure_ascii=False, separators=(',', ':')),
                         t(when), actor)

        for when, author, text in r.get('comments', []):
            com_id += 1
            comment.add(com_id, rid, author, text, False, t(when), author)

    site_item = Table('site_action_item', ['id', 'study_id', 'site_id', 'identified_date', 'description',
                                           'resolution', 'assigned_to', 'status', 'resolved_date', 'create_dttm',
                                           'update_dttm', 'create_user_id', 'update_user_id'])
    for tk in tracker_order:
        it = tracker[tk]
        site_item.add(it['id'], it['study'], it['site'], d(it['identified']), it['desc'], it['resolution'],
                      it['assigned'], it['status'], d(it['resolved']) if it['status'] == 'RESOLVED' else None,
                      it['created'], it['updated'], it['cra'], it['cra'])

    bank = Table('question_bank', ['id', 'report_type', 'section_hint', 'label', 'order_index',
                                   'create_dttm', 'create_user_id'])
    bank_field = Table('question_bank_field', ['id', 'bank_id', 'field_label', 'answer_type', 'response',
                                               'order_index', 'is_required', 'create_dttm', 'create_user_id'])
    for i, (rtype, hint, label, atype, response, required) in enumerate(QUESTION_BANK, 1):
        bank.add(i, rtype, hint, label, i, t('2025-01-06T09:00:00'), ADMIN)
        # 데모 뱅크 항목은 입력칸 1개씩 — 화면에서 늘려볼 수 있음
        bank_field.add(i, i, None, atype, response, 0, required, t('2025-01-06T09:00:00'), ADMIN)

    tables = [user, study, site, member, study_site, template, section, question, field, site_item, rpt,
              report_item, answer, attendee, history, snapshot, comment, bank, bank_field]
    out = ['-- 데모 사이트 시드 데이터. seed/generate_demo_seed.py 로 생성 — 직접 고치지 말 것.',
           '-- schema.sql 을 막 적용한 빈 DB 에 넣는 것을 전제로 함. 모든 계정 비밀번호: password',
           '-- 인물·기관·주소·스터디 코드는 모두 가상.',
           '',
           'SET NAMES utf8mb4;',
           'SET FOREIGN_KEY_CHECKS = 0;',
           'START TRANSACTION;',
           '']
    out += [tbl.render() for tbl in tables]
    out += ['COMMIT;', 'SET FOREIGN_KEY_CHECKS = 1;', '']
    return '\n'.join(out)


if __name__ == '__main__':
    print(build(), end='')
