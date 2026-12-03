extends Node
## Stills of every scene of a lab round, as shots/.../ParallaxShots takes them with libGDX: the same page, the same 60
## units/s scroll stepped at 1/60 s, grabbed 0, 6 and 12 s in. engines/godot/tools/frame-check.sh runs it and compares
## the two sets. A scene's "transfer" (one, or a list) and "tint" start a cross-fade or a tint at the same step as the
## lab (a transfer's "style": {"kind": "DEPTH_STAGGER", "stagger": 1}, r249; "DISSOLVE", r250; "THROUGH_COLOR", r251;
## "FOG_CREEP", r252), its "speedY" scrolls it up too, and its "resize" resizes the window mid-scroll. Its "hooks" draw
## the page's EMPTY layers: each stretches the atlas region it names over every tile it is handed (r177). Its
## "sequenceSeed" draws the SEQUENCE layers from that game seed (r183). Its "zoom": [1, 0.5] zooms the camera straight
## from the first at 0 s to the second at 12 s, set before each still, and its "dolly": true dollies it (r278). Its
## "detail": "MEDIUM" draws it at that PlaxDetail.Level, "detailDefault": {"mirror": "MEDIUM"} every layer from those
## levels and "layerDetail": {"mist": {"shown": "MEDIUM"}} the layers of that name (r464).
##   godot --path engines/godot res://tests/shots.tscn -- <repo root> <round dir> <out dir>

const SPEED := 60.0
const SHOT_TIMES := [0, 6, 12]

# The layer names the last scene drew from levels of their own.
var _detailed: Array[String] = []


func _ready() -> void:
	var args := OS.get_cmdline_user_args()
	var root: String = args[0]
	var round_dir: String = root.path_join(args[1])
	var out: String = args[2]
	DirAccess.make_dir_recursive_absolute(out)
	var round = JSON.parse_string(FileAccess.get_file_as_string(round_dir.path_join("round.json")))
	var bg := PlaxBackground.new()
	bg.auto_act = false
	add_child(bg)
	var step := _f32(1.0 / 60.0)
	for scene in round.scenes:
		await _resize_window(Vector2i(1280, 720))
		bg.load_page(root.path_join(scene.page), root.path_join(scene.atlasDir))
		_set_hooks(bg, scene.get("hooks", {}))
		if scene.has("sequenceSeed"):
			bg.set_sequence_seed(int(scene.sequenceSeed))
		else:
			bg.clear_sequence_seed()
		bg.tint_to(Color.WHITE, 0)
		bg.dolly = scene.get("dolly", false)
		_set_details(bg, scene)
		# Where the game puts the WISPS layers' sun (Round.java's "cloudSun", r558); without it, each page's own.
		var sun: Array = scene.get("cloudSun", [])
		if sun.is_empty():
			bg.clear_cloud_sun()
		else:
			bg.set_cloud_sun(sun[0], sun[1])
		var zoom: Array = scene.get("zoom", [1.0, 1.0])
		bg.speed_constant_x = SPEED
		bg.speed_constant_y = scene.get("speedY", 0.0)
		var resize: Dictionary = scene.get("resize", {})
		# One transfer, or a list of them started one after the other.
		var transfers = scene.get("transfer", [])
		transfers = [transfers] if transfers is Dictionary else transfers.duplicate()
		var tint: Dictionary = scene.get("tint", {})
		# The libGDX loop adds a float step to a float time: count its steps the same way, in float32.
		var time := PackedFloat32Array([0.0])
		for at in SHOT_TIMES:
			while time[0] < at:
				while not transfers.is_empty() and time[0] >= transfers[0].at:
					_transfer(bg, root, scene, transfers.pop_front())
				if not resize.is_empty() and time[0] >= resize.at:
					await _resize_window(Vector2i(resize.size[0], resize.size[1]))
					resize = {}
				if not tint.is_empty() and time[0] >= tint.at:
					var c: Array = tint.color
					bg.tint_to(Color(c[0], c[1], c[2], c[3]), tint.seconds)
					tint = {}
				bg.act(step)
				time[0] = time[0] + step
			# As ParallaxShots.zoomAt, in float32.
			bg.zoom = _f32(zoom[0] + (zoom[1] - zoom[0]) * (at / 12.0))
			await RenderingServer.frame_post_draw
			await RenderingServer.frame_post_draw
			var image := get_viewport().get_texture().get_image()
			image.save_png(out.path_join("%s-t%d.png" % [scene.id, at]))
		print("shots: ", scene.id)
	get_tree().quit()


## Resizes the window, and waits until the viewport has the new size (PlaxBackground follows it on size_changed).
func _resize_window(size: Vector2i) -> void:
	if get_window().size == size:
		return
	get_window().size = size
	for i in 300:
		await RenderingServer.frame_post_draw
		if Vector2i(get_viewport().get_visible_rect().size) == size:
			return
	push_error("shots: the window stayed %s, not %s" % [get_viewport().get_visible_rect().size, size])


## A hook per EMPTY layer the scene names, drawing a region of the page's atlas; the scene before's are removed.
static func _set_hooks(bg: PlaxBackground, hooks: Dictionary) -> void:
	for layer_name in bg._hooks.keys():
		bg.set_layer_hook(layer_name, Callable())
	for layer_name in hooks:
		var region: Dictionary = bg.atlas.find_region(hooks[layer_name].region, int(hooks[layer_name].position))
		# "planet": round a planet, stood on its tile's foot, placed and turned as the planet says (r347).
		var planet: bool = hooks[layer_name].get("planet", false)
		bg.set_layer_hook(layer_name, func(canvas: CanvasItem, rect: Rect2, modulate: Color, l: Dictionary) -> void:
			var at := rect
			if planet:
				var foot := Vector2(rect.get_center().x, rect.end.y)
				canvas.draw_set_transform(bg.planet_place_at(l, foot), bg.planet_angle_at(l, foot.x))
				at.position = Vector2(-rect.size.x / 2, -rect.size.y)
			canvas.draw_texture_rect_region(region.texture, at,
					Rect2(region.x, region.y, region.width, region.height), modulate))


## Into the scene's transfer page, or into the page on screen when it names none.
static func _transfer(bg: PlaxBackground, root: String, scene: Dictionary, transfer: Dictionary) -> void:
	var style := _style(transfer.get("style", {}))
	if not transfer.has("page"):
		bg.transfert_into(bg.page, bg.atlas, transfer.seconds, style)
		return
	var page := PlaxPage.load_page(root.path_join(transfer.page))
	var atlas_dir: String = root.path_join(transfer.get("atlasDir", scene.atlasDir))
	bg.transfert_into(page, PlaxAtlas.load_atlas(atlas_dir.path_join(page.atlas_name)), transfer.seconds, style)


## A transfer's "style": {"kind": "DEPTH_STAGGER", "stagger": 1} or {"kind": "DISSOLVE", "patches": 5,
## "softness": 0.08, "stagger": 0.5} or {"kind": "THROUGH_COLOR", "color": "ffffff", "stagger": 0} or {"kind":
## "FOG_CREEP", "color": "eef2f7", "stagger": 1}; none, or another kind: a plain fade (null), as ParallaxShots.style.
static func _style(style: Dictionary) -> PlaxTransfertStyle:
	if style.get("kind", "") == "DEPTH_STAGGER":
		return PlaxTransfertStyle.depth_stagger(style.get("stagger", 0.0))
	if style.get("kind", "") == "DISSOLVE":
		return PlaxTransfertStyle.dissolve(style.get("patches", 5.0), style.get("softness", 0.08), style.get("stagger", 0.0))
	if style.get("kind", "") == "THROUGH_COLOR":
		return PlaxTransfertStyle.through_color(Color.html(style.get("color", "ffffff")), style.get("stagger", 0.0))
	if style.get("kind", "") == "FOG_CREEP":
		return PlaxTransfertStyle.fog_creep(Color.html(style.get("color", "ffffff")), style.get("stagger", 0.0))
	return null


static func _f32(value: float) -> float:
	return PackedFloat32Array([value])[0]


## The scene's detail level and rules (Round.java's "detail", "detailDefault", "layerDetail"); the last scene's go.
func _set_details(bg: PlaxBackground, scene: Dictionary) -> void:
	for layer_name in _detailed:
		bg.set_layer_detail(layer_name, {})
	_detailed.clear()
	bg.set_layer_default_detail(_levels(scene.get("detailDefault", {})))
	var named: Dictionary = scene.get("layerDetail", {})
	for layer_name in named:
		bg.set_layer_detail(layer_name, _levels(named[layer_name]))
		_detailed.append(layer_name)
	bg.detail = PlaxDetail.Level[scene.get("detail", "HIGH")]


## {"shown": "HIGH", ...} as PlaxDetail's levels.
func _levels(names: Dictionary) -> Dictionary:
	var levels := {}
	for key in names:
		levels[key] = PlaxDetail.Level[names[key]]
	return levels
