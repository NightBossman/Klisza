use crate::Result;
use resvg::tiny_skia::{Path, PathSegment};
use resvg::usvg::{
    self, BlendMode, FillRule, LineCap, LineJoin, Node, Paint, PaintOrder, SpreadMethod,
};
use std::fmt::Write;

/// Android has no blur, masks or group alpha, so unsupported SVG features fail
/// the generator instead of silently rendering differently on the phone.
pub fn vector_drawable(svg: &str, size_dp: u32) -> Result<String> {
    let tree = usvg::Tree::from_str(svg, &usvg::Options::default())?;
    let mut body = String::new();
    let mut gradients = false;
    children(tree.root(), 1, &mut body, &mut gradients)?;
    let mut xml =
        String::from("<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n");
    if gradients {
        xml.push_str("    xmlns:aapt=\"http://schemas.android.com/aapt\"\n");
    }
    write!(
        xml,
        "    android:width=\"{size_dp}dp\" android:height=\"{size_dp}dp\"\n    \
         android:viewportWidth=\"{}\" android:viewportHeight=\"{}\">\n{body}</vector>\n",
        num(tree.size().width()),
        num(tree.size().height())
    )?;
    Ok(xml)
}

fn children(
    group: &usvg::Group,
    depth: usize,
    out: &mut String,
    gradients: &mut bool,
) -> Result<()> {
    for node in group.children() {
        match node {
            Node::Group(child) => write_group(child, depth, out, gradients)?,
            Node::Path(path) => write_path(path, depth, out, gradients)?,
            _ => return Err("VectorDrawable supports only paths and groups".into()),
        }
    }
    Ok(())
}

fn write_group(
    group: &usvg::Group,
    depth: usize,
    out: &mut String,
    gradients: &mut bool,
) -> Result<()> {
    if group.opacity().get() < 1.0
        || group.mask().is_some()
        || !group.filters().is_empty()
        || group.blend_mode() != BlendMode::Normal
    {
        return Err(
            "Group opacity, masks, filters and blending have no VectorDrawable form".into(),
        );
    }
    let ts = group.transform();
    if ts.kx != 0.0 || ts.ky != 0.0 {
        return Err("Rotated or skewed groups are not supported".into());
    }
    let indent = "    ".repeat(depth);
    write!(out, "{indent}<group")?;
    for (name, value, default) in [
        ("scaleX", ts.sx, 1.0),
        ("scaleY", ts.sy, 1.0),
        ("translateX", ts.tx, 0.0),
        ("translateY", ts.ty, 0.0),
    ] {
        if value != default {
            write!(out, " android:{name}=\"{}\"", num(value))?;
        }
    }
    out.push_str(">\n");
    if let Some(clip) = group.clip_path() {
        if !clip.transform().is_identity() || clip.clip_path().is_some() {
            return Err("Clip paths must be plain paths without transforms".into());
        }
        let mut data = Vec::new();
        for node in clip.root().children() {
            match node {
                Node::Path(path) if path.fill().is_none_or(|f| f.rule() == FillRule::NonZero) => {
                    data.push(path_data(path.data()));
                }
                _ => return Err("Clip paths may contain only non-zero paths".into()),
            }
        }
        writeln!(
            out,
            "{indent}    <clip-path android:pathData=\"{}\"/>",
            data.join(" ")
        )?;
    }
    children(group, depth + 1, out, gradients)?;
    writeln!(out, "{indent}</group>")?;
    Ok(())
}

fn write_path(
    path: &usvg::Path,
    depth: usize,
    out: &mut String,
    gradients: &mut bool,
) -> Result<()> {
    if !path.is_visible() {
        return Ok(());
    }
    if path.paint_order() != PaintOrder::FillAndStroke {
        return Err("VectorDrawable always paints fill before stroke".into());
    }
    let indent = "    ".repeat(depth);
    let mut attrs = format!("android:pathData=\"{}\"", path_data(path.data()));
    let mut inner = String::new();
    if let Some(fill) = path.fill() {
        paint(
            fill.paint(),
            "fillColor",
            &indent,
            &mut attrs,
            &mut inner,
            gradients,
        )?;
        alpha(&mut attrs, "fillAlpha", fill.opacity().get());
        if fill.rule() == FillRule::EvenOdd {
            attrs.push_str(" android:fillType=\"evenOdd\"");
        }
    }
    if let Some(stroke) = path.stroke() {
        if stroke.dasharray().is_some() {
            return Err("Dashed strokes are not supported".into());
        }
        paint(
            stroke.paint(),
            "strokeColor",
            &indent,
            &mut attrs,
            &mut inner,
            gradients,
        )?;
        write!(
            attrs,
            " android:strokeWidth=\"{}\"",
            num(stroke.width().get())
        )?;
        alpha(&mut attrs, "strokeAlpha", stroke.opacity().get());
        match stroke.linecap() {
            LineCap::Butt => {}
            LineCap::Round => attrs.push_str(" android:strokeLineCap=\"round\""),
            LineCap::Square => attrs.push_str(" android:strokeLineCap=\"square\""),
        }
        match stroke.linejoin() {
            LineJoin::Miter => {}
            LineJoin::Round => attrs.push_str(" android:strokeLineJoin=\"round\""),
            LineJoin::Bevel => attrs.push_str(" android:strokeLineJoin=\"bevel\""),
            LineJoin::MiterClip => return Err("miter-clip joins are not supported".into()),
        }
        if stroke.miterlimit().get() != 4.0 {
            write!(
                attrs,
                " android:strokeMiterLimit=\"{}\"",
                num(stroke.miterlimit().get())
            )?;
        }
    }
    if inner.is_empty() {
        writeln!(out, "{indent}<path {attrs}/>")?;
    } else {
        write!(out, "{indent}<path {attrs}>\n{inner}{indent}</path>\n")?;
    }
    Ok(())
}

fn alpha(attrs: &mut String, name: &str, value: f32) {
    if value < 1.0 {
        attrs.push_str(&format!(" android:{name}=\"{}\"", num(value)));
    }
}

fn paint(
    paint: &Paint,
    name: &str,
    indent: &str,
    attrs: &mut String,
    inner: &mut String,
    gradients: &mut bool,
) -> Result<()> {
    let (kind, base) = match paint {
        Paint::Color(c) => {
            write!(
                attrs,
                " android:{name}=\"#FF{:02X}{:02X}{:02X}\"",
                c.red, c.green, c.blue
            )?;
            return Ok(());
        }
        Paint::LinearGradient(g) => {
            let base: &usvg::BaseGradient = g;
            let kind = format!(
                "android:type=\"linear\" android:startX=\"{}\" android:startY=\"{}\" \
                 android:endX=\"{}\" android:endY=\"{}\"",
                num(g.x1()),
                num(g.y1()),
                num(g.x2()),
                num(g.y2())
            );
            (kind, base)
        }
        Paint::RadialGradient(g) => {
            if g.fx() != g.cx() || g.fy() != g.cy() || g.fr().get() != 0.0 {
                return Err("Radial gradients must not have a focal point".into());
            }
            let base: &usvg::BaseGradient = g;
            let kind = format!(
                "android:type=\"radial\" android:centerX=\"{}\" android:centerY=\"{}\" \
                 android:gradientRadius=\"{}\"",
                num(g.cx()),
                num(g.cy()),
                num(g.r().get())
            );
            (kind, base)
        }
        Paint::Pattern(_) => return Err("Patterns are not supported".into()),
    };
    if !base.transform().is_identity() || base.spread_method() != SpreadMethod::Pad {
        return Err("Gradients must be untransformed and padded".into());
    }
    *gradients = true;
    write!(
        inner,
        "{indent}    <aapt:attr name=\"android:{name}\">\n{indent}        <gradient {kind}>\n"
    )?;
    for stop in base.stops() {
        let a = (stop.opacity().get() * 255.0).round() as u8;
        let c = stop.color();
        writeln!(
            inner,
            "{indent}            <item android:offset=\"{}\" android:color=\"#{a:02X}{:02X}{:02X}{:02X}\"/>",
            num(stop.offset().get()),
            c.red,
            c.green,
            c.blue
        )?;
    }
    write!(
        inner,
        "{indent}        </gradient>\n{indent}    </aapt:attr>\n"
    )?;
    Ok(())
}

fn path_data(path: &Path) -> String {
    let point = |p: resvg::tiny_skia::Point| format!("{},{}", num(p.x), num(p.y));
    path.segments()
        .map(|segment| match segment {
            PathSegment::MoveTo(p) => format!("M{}", point(p)),
            PathSegment::LineTo(p) => format!("L{}", point(p)),
            PathSegment::QuadTo(a, p) => format!("Q{} {}", point(a), point(p)),
            PathSegment::CubicTo(a, b, p) => format!("C{} {} {}", point(a), point(b), point(p)),
            PathSegment::Close => "Z".into(),
        })
        .collect::<Vec<_>>()
        .join(" ")
}

fn num(value: f32) -> String {
    let text = format!("{value:.3}");
    let text = text.trim_end_matches('0').trim_end_matches('.');
    if text == "-0" {
        "0".into()
    } else {
        text.into()
    }
}
