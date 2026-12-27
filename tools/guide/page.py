"""Small helper with which all pages are written."""

SECTIONS = ("purpose", "works", "use", "connects", "builds", "mistakes", "tips")


def page(name, icon, items=None, scenes=(), related=(), title=None, steps=(), **sections):
    """A page of the encyclopedia.

    items:    ids of all blocks and items the page explains; the help button of any of them opens it
    scenes:   names of 3D pictures from scenes.py
    title:    only needed when the page is not simply called like its first item
    steps:    for tutorials: (Ukrainian, Russian) or (Ukrainian, Russian, scene) for every step
    sections: purpose, works, use, connects, builds, mistakes, tips, each as (Ukrainian, Russian)
    """
    unknown = set(sections) - set(SECTIONS)
    assert not unknown, (name, unknown)
    return {"name": name, "icon": icon, "items": list(items if items is not None else [name]), "scenes": list(scenes), "related": list(related),
            "title": title, "steps": list(steps), "sections": {key: sections[key] for key in SECTIONS if key in sections}}
