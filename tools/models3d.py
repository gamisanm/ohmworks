"""Ohmworks 2.3.0: 3D models of the big machines, written as plain JSON block models (open them in Blockbench).

usage: python -I tools/models3d.py

Writes models/block/<machine>.json and <machine>_active.json. The front texture sits on a panel facing north; the
active model shows the animated front and, when tools/glow.py made one, its glow layer at full light.
Each machine here must be registered with shapedMachine (no occlusion) in ModContent, because these models do not
fill the whole block. Run tools/glow.py first: it skips these models (their parent is not a cube) but needs to
have written the glow textures.
"""
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ohmworks')
MODELS = os.path.join(ASSETS, 'models', 'block')
TEX = os.path.join(ASSETS, 'textures', 'block')
GLOW = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}
FACES = ('down', 'up', 'north', 'south', 'west', 'east')
CULL = {'down': (1, 0), 'up': (1, 16), 'north': (2, 0), 'south': (2, 16), 'west': (0, 0), 'east': (0, 16)}


def box(f, t, tex, **faces):
    """An element; tex: the texture of every face, faces: a texture (or (texture, uv), or None to drop) per face."""
    out = {}
    for face in FACES:
        spec = faces.get(face, tex)
        if spec is None:
            continue
        uv = None
        if isinstance(spec, tuple):
            spec, uv = spec
        entry = {'texture': spec}
        if uv:
            entry['uv'] = uv
        axis, edge = CULL[face]
        if (f if edge == 0 else t)[axis] == edge:
            entry['cullface'] = face
        out[face] = entry
    return {'from': list(f), 'to': list(t), 'faces': out}


FULL = [0, 0, 16, 16]


def front_panel(f, t, tex='#side'):
    """The machine's face on the north side of a box, the whole front texture on it."""
    return box(f, t, tex, north=('#front', FULL))


# ------------------------------------------------------------------ the machines
def diesel_generator():
    return {'side': 'diesel_generator_side', 'top': 'diesel_generator_top', 'back': 'diesel_generator_back',
            'dark': 'steel_casing', 'metal': 'machine_casing'}, [
        box((0, 0, 0), (16, 2, 16), '#dark'),
        box((1, 2, 3), (15, 12, 15), '#side', up='#top', south='#back', north='#dark'),
        front_panel((2, 2, 1), (14, 13, 3), '#dark'),
        box((2, 12, 4), (9, 15, 13), '#metal'),
        box((11, 12, 10), (13, 16, 12), '#dark'),
        box((10.5, 12, 9.5), (13.5, 13, 12.5), '#dark'),
    ]


def electrolyzer():
    return {'side': 'electrolyzer_side', 'top': 'electrolyzer_top', 'dark': 'steel_casing', 'metal': 'machine_casing',
            'pipe': 'gas_pipe'}, [
        box((0, 0, 0), (16, 3, 16), '#dark'),
        box((1, 3, 5), (7, 14, 15), '#side', up='#top', north='#metal'),
        box((9, 3, 5), (15, 14, 15), '#side', up='#top', north='#metal'),
        front_panel((3, 3, 1), (13, 12, 5), '#metal'),
        box((3, 14, 9), (5, 16, 11), '#pipe'),
        box((11, 14, 9), (13, 16, 11), '#pipe'),
    ]


def gas_holder():
    return {'side': 'gas_holder_side', 'top': 'gas_holder_top', 'dark': 'steel_casing', 'metal': 'machine_casing'}, [
        box((0, 0, 0), (16, 1, 16), '#dark'),
        # The body is a cross: a wide box and, in front and behind it, a strip each. Two whole boxes crossing
        # would share their top in one plane and flicker against each other.
        box((1, 1, 3), (15, 15, 13), '#side', up='#top', down='#side'),
        box((3, 1, 1), (13, 15, 3), '#side', north=('#front', FULL), south=None),
        box((3, 1, 13), (13, 15, 15), '#side', north=None),
        box((4, 15, 4), (12, 16, 12), '#metal'),
        *band(2, 3),
        *band(13, 14),
    ]


def band(y1, y2):
    """A steel band round the gas holder's cross-shaped body, in three pieces that do not overlap."""
    return [box((0.5, y1, 2.5), (15.5, y2, 13.5), '#dark'),
            box((2.5, y1, 0.5), (13.5, y2, 2.5), '#dark', south=None),
            box((2.5, y1, 13.5), (13.5, y2, 15.5), '#dark', north=None)]


def transformer(name, big):
    tex = {'side': name + '_side', 'top': name + '_top', 'back': name + '_back', 'dark': 'steel_casing',
           'fin': 'radiator', 'ins': 'insulator_stack', 'metal': 'machine_casing'}
    if big:
        els = [box((0, 0, 0), (16, 2, 16), '#dark'),
               front_panel((2, 2, 2), (14, 13, 14), '#side')]
        els[-1]['faces']['up']['texture'] = '#top'
        els[-1]['faces']['south']['texture'] = '#back'
        for z in (3, 5.5, 8, 10.5):
            els.append(box((0, 3, z), (2, 12, z + 1), '#fin'))
            els.append(box((14, 3, z), (16, 12, z + 1), '#fin'))
        for x in (3.5, 7, 10.5):
            els.append(box((x, 13, 6), (x + 2, 16, 8), '#ins'))
        els.append(box((3, 13, 10), (13, 15, 13), '#metal'))
    else:
        els = [box((1, 0, 1), (15, 2, 15), '#dark'),
               front_panel((3, 2, 3), (13, 12, 13), '#side')]
        els[-1]['faces']['up']['texture'] = '#top'
        els[-1]['faces']['south']['texture'] = '#back'
        for z in (4, 6.5, 9, 11.5):
            els.append(box((1, 3, z), (3, 11, z + 1), '#fin'))
            els.append(box((13, 3, z), (15, 11, z + 1), '#fin'))
        for x in (5, 9):
            els.append(box((x, 12, 7), (x + 2, 16, 9), '#ins'))
    return tex, els


def nuclear_reactor():
    return {'base': 'concrete', 'vessel': 'steel_casing', 'dark': 'turbine_casing', 'pipe': 'fluid_pipe',
            'side': 'steel_casing'}, [
        box((0, 0, 0), (16, 2, 16), '#base'),
        front_panel((3, 2, 1), (13, 14, 15), '#vessel'),
        box((1, 2, 3), (15, 14, 13), '#vessel'),
        box((4, 14, 4), (12, 15.5, 12), '#vessel'),
        box((5, 15.5, 5), (6.5, 16, 6.5), '#dark'),
        box((9.5, 15.5, 5), (11, 16, 6.5), '#dark'),
        box((5, 15.5, 9.5), (6.5, 16, 11), '#dark'),
        box((9.5, 15.5, 9.5), (11, 16, 11), '#dark'),
        box((0.5, 2, 13), (2.5, 16, 15), '#pipe'),
        box((13.5, 2, 13), (15.5, 16, 15), '#pipe'),
    ]


def steam_turbine():
    return {'casing': 'turbine_casing', 'base': 'steel_casing', 'shaft': 'shaft', 'pipe': 'fluid_pipe',
            'side': 'turbine_casing'}, [
        box((0, 0, 1), (16, 3, 15), '#base'),
        box((1, 3, 3), (15, 13, 13), '#casing'),
        box((1, 5, 1), (15, 11, 15), '#casing'),
        front_panel((5, 3, 0), (11, 9, 1), '#base'),
        box((0, 7, 7), (1, 9, 9), '#shaft'),
        box((15, 7, 7), (16, 9, 9), '#shaft'),
        box((6, 13, 6), (10, 16, 10), '#base'),
        box((5.5, 15, 5.5), (10.5, 16, 10.5), '#base'),
        box((3.5, 2.5, 2.5), (4.5, 13.5, 13.5), '#base'),
        box((3.5, 4.5, 0.5), (4.5, 11.5, 15.5), '#base'),
        box((11.5, 2.5, 2.5), (12.5, 13.5, 13.5), '#base'),
        box((11.5, 4.5, 0.5), (12.5, 11.5, 15.5), '#base'),
    ]


def wind_turbine():
    """The nacelle on a short mount; the rotor in front of it is drawn by client/WindRenderer."""
    return {'side': 'wind_turbine_side', 'top': 'wind_turbine_top', 'back': 'wind_turbine_back',
            'dark': 'steel_casing', 'metal': 'machine_casing'}, [
        box((5, 0, 5), (11, 4, 11), '#dark'),
        box((3, 4, 1), (13, 12, 16), '#side', up='#top', south='#back', north='#metal', down='#dark'),
        box((5, 5, 0), (11, 11, 1), '#metal'),
    ]


def wind_item():
    """The turbine as an item: the nacelle with a still rotor, since the block renderer does not draw items.
    Model rotations go in steps of 22.5 degrees, so the lower blades stand at 135 and 225 degrees, not 120 and 240."""
    textures, elements = wind_turbine()
    tex = {k: 'ohmworks:block/' + v for k, v in textures.items()}
    tex.update(front='ohmworks:block/wind_turbine_front', particle='ohmworks:block/wind_turbine_side',
               blade='ohmworks:block/shape/porcelain', steel='ohmworks:block/shape/steel')
    els = [json.loads(json.dumps(e)) for e in elements]
    for e in els:
        for face in e['faces'].values():
            face.pop('cullface', None)
    els.append(box((7, 7, -1.5), (9, 9, 0), '#steel'))
    els.append(box((6, 6, -2.5), (10, 10, -1.5), '#steel'))
    origin = [8, 8, -2]
    for angle in (0, 45, -45):
        # an upright blade; the lower two are downward blades turned by 45 degrees either way
        if angle == 0:
            root, tip = box((6, 10, -2.4), (10, 17, -1.4), '#blade'), box((6.5, 17, -2.3), (9.5, 24, -1.5), '#blade')
        else:
            root, tip = box((6, -1, -2.4), (10, 6, -1.4), '#blade'), box((6.5, -8, -2.3), (9.5, -1, -1.5), '#blade')
        for b in (root, tip):
            if angle:
                b['rotation'] = {'origin': origin, 'axis': 'z', 'angle': angle}
            els.append(b)
    # parts reaching outside the block would take their automatic UVs from neighbouring atlas sprites
    for e in els:
        if e['faces'] and next(iter(e['faces'].values()))['texture'] in ('#blade', '#steel'):
            for face in e['faces'].values():
                face['uv'] = [0, 0, 16, 16]
    s = lambda k: [k, k, k]
    display = {
        'gui': {'rotation': [20, 160, 0], 'translation': [0, -0.5, 0], 'scale': s(0.5)},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': s(0.18)},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': s(0.36)},
        'head': {'rotation': [0, 180, 0], 'translation': [0, 6, 0], 'scale': s(0.5)},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': s(0.22)},
        'thirdperson_lefthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': s(0.22)},
        'firstperson_righthand': {'rotation': [0, 135, 0], 'translation': [0, 4, 0], 'scale': s(0.22)},
        'firstperson_lefthand': {'rotation': [0, 135, 0], 'translation': [0, 4, 0], 'scale': s(0.22)},
    }
    model = {'gui_light': 'side', 'textures': tex, 'elements': els, 'display': display}
    path = os.path.join(ASSETS, 'models', 'item', 'wind_turbine.json')
    with open(path, 'w', encoding='utf-8') as fh:
        json.dump(model, fh, indent=2)


MACHINES = {
    'wind_turbine': wind_turbine,
    'diesel_generator': diesel_generator,
    'electrolyzer': electrolyzer,
    'gas_holder': gas_holder,
    'small_transformer': lambda: transformer('small_transformer', False),
    'medium_transformer': lambda: transformer('medium_transformer', True),
    'nuclear_reactor': nuclear_reactor,
    'steam_turbine': steam_turbine,
}


def write(name, textures, elements, active):
    tex = {k: 'ohmworks:block/' + v for k, v in textures.items()}
    front = name + ('_front_active' if active else '_front')
    if not os.path.exists(os.path.join(TEX, front + '.png')):
        front = name + '_front'
    tex['front'] = 'ohmworks:block/' + front
    tex['particle'] = tex.get('side', tex['front'])
    els = [json.loads(json.dumps(e)) for e in elements]
    glow = name + '_front_glow'
    if active and os.path.exists(os.path.join(TEX, glow + '.png')):
        tex['glow'] = 'ohmworks:block/' + glow
        for e in elements:
            north = e['faces'].get('north')
            if north and north['texture'] == '#front':
                face = dict(north, texture='#glow', forge_data=GLOW)
                els.append({'from': e['from'], 'to': e['to'], 'faces': {'north': face}})
    model = {'parent': 'block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': True,
             'textures': tex, 'elements': els}
    path = os.path.join(MODELS, name + ('_active' if active else '') + '.json')
    with open(path, 'w', encoding='utf-8') as fh:
        json.dump(model, fh, indent=2)


def main():
    for name, make in MACHINES.items():
        textures, elements = make()
        write(name, textures, elements, False)
        if os.path.exists(os.path.join(MODELS, name + '_active.json')):
            write(name, textures, elements, True)
        print('model', name, len(elements), 'elements')
    wind_item()
    print('item model wind_turbine')


if __name__ == '__main__':
    main()
