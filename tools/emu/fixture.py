"""Erfundene Daten für die Sicherungsdatei: ein Mann, 42, will abnehmen."""
import json, datetime as dt, random
def ms(d, h, m=0):
    return int(dt.datetime(d.year, d.month, d.day, h, m).astimezone().timestamp() * 1000)
def build(design="KACHELRAD", sex="MALE", days=30, **over):
    r = random.Random(3); today = dt.date(2026, 12, 29); off = 3600
    foods, works, weights, mind = [], [], [], []
    B = [("Haferflocken, 60 g", 223, 8, 35, 4, 1), ("Vollkornbrot, 100 g", 220, 8, 40, 2, 2), ("Skyr, 200 g", 126, 22, 8, 0, 8)]
    L = [("Hähnchenbrust, 180 g", 190, 42, 0, 2, 0), ("Nudeln, gekocht, 250 g", 370, 13, 72, 2, 2), ("Kartoffeln, gekocht, 300 g", 220, 6, 45, 0, 2)]
    D = [("Lachs, 150 g", 300, 30, 0, 20, 0), ("Gemischter Salat mit Joghurtdressing, 250 g", 160, 5, 14, 9, 9), ("Käsebrot mit Butter und Tomate, 140 g", 390, 16, 38, 19, 3)]
    S = [("Apfel, 150 g", 80, 0, 18, 0, 15), ("Banane, 120 g", 110, 1, 25, 0, 20), ("Schokolade, 30 g", 160, 2, 16, 10, 15)]
    for i in range(days, -1, -1):
        d = today - dt.timedelta(days=i)
        for (h, mt, P) in ((8, 1, B), (13, 2, L), (19, 3, D), (16, 4, S)):
            if i == 0 and h > 13: continue
            for (n, k, p, c, f, s) in r.sample(P, 2 if mt != 4 else 1):
                foods.append(dict(t=ms(d, h, r.randrange(40)), o=off, n=n, kcal=k, m=mt, p=p, c=c, f=f, s=s))
        if i % 3 == 0 or i < 2: weights.append(dict(t=ms(d, 7, 5), o=off, kg=round(92.4 - (days - i) * 0.09 + r.uniform(-.3, .3), 1)))
        if i % 9 == 4: works.append(dict(a=ms(d, 10), b=ms(d, 11), o=off, type=74, n="Schwimmen", kcal=420, id=f"seed-{i}"))
        if i > 0:
            n = dict(d=str(d), m=r.randint(2, 5), e=r.randint(2, 5), s=r.randint(1, 4), f=r.sample(["CALM", "CONTENT", "TIRED", "STRESSED", "PROUD"], 2))
            if sex == "FEMALE" and i % 28 in (18, 19, 20, 21, 22): n.update(b="MEDIUM", y=["CRAMPS"])
            mind.append(n)
    T = lambda v: dict(t="b" if isinstance(v, bool) else "i" if isinstance(v, int) else "f" if isinstance(v, float) else "s", v=v)
    p = dict(daily_kcal_goal=2100, target_weight=82.0, listen_on_open=False, user_name="Max", start_weight=92.4, plan_done=True, sex=sex, age=42, height_cm=181.0,
             activity="SITTING", direction="LOSE", plan_protein=150, plan_weight=90.0, celebrated_kg=3, design_choice=design, water_log="", mind_log=json.dumps(dict(days=mind, checks=[])))
    p.update(over)
    body = [dict(id=i + 1, d=str(today - dt.timedelta(days=30 - 14 * i)), v=dict(zip(PARTS, [float(x - i) for x in (104, 99, 106, 60, 36, 40)]))) for i in range(3)]
    return json.dumps(dict(app="HealthBuddy", version=2, hadKeys=False, prefs=dict(healthbuddy={k: T(v) for k, v in p.items()}, healthbuddy_costs={}, healthbuddy_body=dict(measurements=T(json.dumps(body))))
        , health=dict(foods=foods, workouts=works, weights=weights)))
PARTS = ["CHEST", "WAIST", "HIPS", "THIGH", "UPPER_ARM", "NECK"]
