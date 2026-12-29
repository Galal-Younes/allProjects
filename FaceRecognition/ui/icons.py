"""A small, consistent set of 24-unit outline icons for the desktop UI."""
import math


def draw_icon(canvas, name, x, y, size, color, width=1.7):
    scale = size / 24

    def points(values):
        return [coordinate for i in range(0, len(values), 2)
                for coordinate in (x + values[i] * scale, y + values[i + 1] * scale)]

    def line(*values):
        canvas.create_line(*points(values), fill=color, width=width, capstyle="round", joinstyle="round")

    def oval(a, b, c, d):
        canvas.create_oval(*points((a, b, c, d)), outline=color, width=width)

    def box(a, b, c, d):
        canvas.create_rectangle(*points((a, b, c, d)), outline=color, width=width)

    if name == "brand":
        line(8, 3, 3, 3, 3, 8)
        line(16, 3, 21, 3, 21, 8)
        line(3, 16, 3, 21, 8, 21)
        line(21, 16, 21, 21, 16, 21)
        oval(8, 6, 16, 15)
        line(6.5, 19, 9, 16.5, 15, 16.5, 17.5, 19)
    elif name == "dashboard":
        for a, b in ((3, 3), (13, 3), (3, 13), (13, 13)):
            box(a, b, a + 8, b + 8)
    elif name == "person":
        oval(8, 3, 16, 11)
        line(4, 21, 5, 17, 8, 14, 16, 14, 19, 17, 20, 21)
    elif name == "add":
        oval(6, 3, 14, 11)
        line(2, 21, 3, 17, 7, 14, 13, 14, 16, 16)
        line(19, 13, 19, 21)
        line(15, 17, 23, 17)
    elif name == "camera":
        line(3, 7, 7, 7, 9, 4, 15, 4, 17, 7, 21, 7, 21, 20, 3, 20, 3, 7)
        oval(8, 9, 16, 17)
    elif name == "image":
        box(3, 4, 21, 20)
        oval(6, 7, 10, 11)
        line(4, 18, 10, 12, 14, 16, 17, 13, 21, 17)
    elif name == "database":
        oval(3, 3, 21, 9)
        line(3, 6, 3, 18, 6, 21, 18, 21, 21, 18, 21, 6)
        line(3, 12, 6, 15, 18, 15, 21, 12)
    elif name == "chart":
        line(3, 3, 3, 21, 22, 21)
        line(7, 16, 12, 11, 16, 14, 21, 6)
    elif name == "settings":
        oval(8, 8, 16, 16)
        oval(5, 5, 19, 19)
        for i in range(8):
            a = math.pi * i / 4
            line(12 + 7 * math.cos(a), 12 + 7 * math.sin(a),
                 12 + 10 * math.cos(a), 12 + 10 * math.sin(a))
    elif name == "moon":
        line(18, 18, 14, 21, 8, 20, 4, 16, 3, 10, 6, 5, 10, 3, 9, 8, 11, 13, 15, 17, 18, 18)
    elif name == "sun":
        oval(8, 8, 16, 16)
        for i in range(8):
            a = math.pi * i / 4
            line(12 + 6 * math.cos(a), 12 + 6 * math.sin(a),
                 12 + 9 * math.cos(a), 12 + 9 * math.sin(a))
    elif name == "folder":
        line(3, 19, 3, 5, 9, 5, 12, 8, 21, 8, 21, 19, 3, 19)
    elif name == "check":
        line(4, 12, 9, 17, 20, 6)
    elif name == "close":
        line(6, 6, 18, 18)
        line(18, 6, 6, 18)
    elif name == "play":
        line(7, 4, 20, 12, 7, 20, 7, 4)
    elif name == "stop":
        box(5, 5, 19, 19)
    elif name == "layers":
        line(3, 8, 12, 3, 21, 8, 12, 13, 3, 8)
        line(3, 12, 12, 17, 21, 12)
        line(3, 16, 12, 21, 21, 16)
    elif name == "activity":
        line(2, 12, 7, 12, 10, 5, 14, 19, 17, 12, 22, 12)
    elif name == "search":
        oval(3, 3, 16, 16)
        line(14, 14, 21, 21)
    elif name == "trash":
        line(4, 7, 20, 7)
        line(9, 7, 9, 4, 15, 4, 15, 7)
        line(6, 7, 7, 21, 17, 21, 18, 7)
    elif name == "chevron":
        line(9, 5, 16, 12, 9, 19)
    elif name == "chip":
        box(6, 6, 18, 18)
        box(9, 9, 15, 15)
        for p in (8, 12, 16):
            line(p, 3, p, 6)
            line(p, 18, p, 21)
            line(3, p, 6, p)
            line(18, p, 21, p)
