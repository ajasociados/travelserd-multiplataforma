// Dibuja el icono de TravelsERD (1024×1024): cielo, sol, mar y una palmera.
// Uso: swift Icon/make-icon.swift Icon/icon-1024.png
import AppKit
let s: CGFloat = 1024
let img = NSImage(size: NSSize(width: s, height: s))
img.lockFocus()
let ctx = NSGraphicsContext.current!.cgContext
// Cielo
let sky = NSGradient(colors: [NSColor(red: 0.13, green: 0.42, blue: 0.86, alpha: 1), NSColor(red: 0.45, green: 0.80, blue: 0.98, alpha: 1)])!
sky.draw(in: NSRect(x: 0, y: 0, width: s, height: s), angle: -90)
// Sol
NSColor(red: 1, green: 0.72, blue: 0.2, alpha: 1).setFill()
NSBezierPath(ovalIn: NSRect(x: 560, y: 560, width: 300, height: 300)).fill()
// Mar
let sea = NSBezierPath()
sea.move(to: NSPoint(x: 0, y: 380))
sea.curve(to: NSPoint(x: s, y: 380), controlPoint1: NSPoint(x: 340, y: 450), controlPoint2: NSPoint(x: 680, y: 310))
sea.line(to: NSPoint(x: s, y: 0)); sea.line(to: NSPoint(x: 0, y: 0)); sea.close()
NSGradient(colors: [NSColor(red: 0.0, green: 0.62, blue: 0.72, alpha: 1), NSColor(red: 0.0, green: 0.36, blue: 0.55, alpha: 1)])!.draw(in: sea, angle: -90)
// Arena
let sand = NSBezierPath()
sand.move(to: NSPoint(x: 0, y: 230))
sand.curve(to: NSPoint(x: 560, y: 0), controlPoint1: NSPoint(x: 260, y: 250), controlPoint2: NSPoint(x: 420, y: 120))
sand.line(to: NSPoint(x: 0, y: 0)); sand.close()
NSColor(red: 0.98, green: 0.86, blue: 0.62, alpha: 1).setFill(); sand.fill()
// Tronco de palmera
let trunk = NSBezierPath()
trunk.move(to: NSPoint(x: 230, y: 150))
trunk.curve(to: NSPoint(x: 330, y: 650), controlPoint1: NSPoint(x: 230, y: 380), controlPoint2: NSPoint(x: 290, y: 540))
trunk.lineWidth = 46; trunk.lineCapStyle = .round
NSColor(red: 0.45, green: 0.28, blue: 0.14, alpha: 1).setStroke(); trunk.stroke()
// Hojas
NSColor(red: 0.10, green: 0.55, blue: 0.25, alpha: 1).setFill()
let top = NSPoint(x: 330, y: 650)
for (dx, dy) in [(-260.0, -60.0), (-200.0, 120.0), (40.0, 210.0), (250.0, 90.0), (280.0, -90.0)] {
  let leaf = NSBezierPath()
  leaf.move(to: top)
  leaf.curve(to: NSPoint(x: top.x + dx, y: top.y + dy), controlPoint1: NSPoint(x: top.x + dx * 0.4, y: top.y + dy * 0.4 + 90), controlPoint2: NSPoint(x: top.x + dx * 0.8, y: top.y + dy * 0.8 + 50))
  leaf.curve(to: top, controlPoint1: NSPoint(x: top.x + dx * 0.7, y: top.y + dy * 0.7 - 30), controlPoint2: NSPoint(x: top.x + dx * 0.3, y: top.y + dy * 0.3 - 20))
  leaf.fill()
}
// Franja con los colores de la bandera
NSColor(red: 0.0, green: 0.18, blue: 0.47, alpha: 1).setFill(); NSRect(x: 620, y: 110, width: 150, height: 70).fill()
NSColor(red: 0.81, green: 0.08, blue: 0.17, alpha: 1).setFill(); NSRect(x: 790, y: 110, width: 150, height: 70).fill()
NSColor.white.setFill(); NSRect(x: 770, y: 110, width: 20, height: 70).fill()
let p = NSMutableParagraphStyle(); p.alignment = .center
("RD" as NSString).draw(in: NSRect(x: 600, y: 190, width: 360, height: 220), withAttributes: [.font: NSFont.systemFont(ofSize: 190, weight: .heavy), .foregroundColor: NSColor.white, .paragraphStyle: p])
img.unlockFocus()
_ = ctx
let rep = NSBitmapImageRep(data: img.tiffRepresentation!)!
let out = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: 1024, pixelsHigh: 1024, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState(); NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: out)
rep.draw(in: NSRect(x: 0, y: 0, width: 1024, height: 1024)); NSGraphicsContext.restoreGraphicsState()
try! out.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: CommandLine.arguments[1]))
