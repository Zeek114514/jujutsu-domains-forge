# 第三方素材与许可边界

项目代码及自行实现的渲染、模型几何、玩法逻辑采用根目录 MIT 许可。该许可不涵盖第三方作品、角色、台词和第三方录音。

## 角色台词与相关音效

1.19.2 的两段魔虚罗召唤语音为用户提供的 AI 合成录音。伏黑宿傩 NPC 使用 `sounds/mahoraga_npc_summon.ogg`，仿宿傩玩家使用 `sounds/mahoraga_player_summon.ogg`。

1.19.1 的宿傩变身台词「一秒やる、どけ」使用现有日语录音的人声分离片段。游戏资源为 `sounds/sukuna_transform_voice.ogg`。第三方录音的权利归相应权利人。[原片段](https://www.youtube.com/watch?v=Ojv7QUBQIrs)

五条变身台词「大丈夫、僕最強だから」取自 TOHO animation 官方剪辑的 13.98–16.92 秒，经人声分离及基础降噪。游戏资源为 `sounds/gojo_transform_voice.ogg`。录音权利归相应权利人。[官方剪辑](https://www.youtube.com/watch?v=6ImI4mNKucs)

1.3.0的术式音频曾由`tools/generate_limitless_assets.py`程序合成。1.3.1按用户要求替换为Myinstants用户上传片段，拆成苍、赫、茈各自的语音、蓄力、发射和命中事件。其来源、裁剪和哈希见[新术式音频记录](requested_limitless/README.md)；未确认通用再分发许可，不属于MIT或CC0音频。`limitless_glow.png`和原合成生成器仍为项目MIT资产。

- 五条展开台词：Soundboards.gg 的 Gojo Domain Expansion 公开音频。
- 宿傩展开台词：Myinstants 的 Malevolent Shrine 同名公开候选片段；没有断言与此前参考站点文件完全一致。
- 灶·开台词：用户选中的 Soundboards.gg / Isuk「sukuna fire arrow audio」短片段，截取原文件 5.00–7.75 秒；来源及处理见 `requested_voice/fuga_manifest.json`。
- 灶·开射出与爆燃声：经用户要求，继续使用同一录音的 7.75–8.35 秒与 9.54–15.95 秒，分成两个随游戏阶段触发的音效；许可边界同该录音，处理记录同上。
- 三种刀风和两种命中：来自 Myinstants 的角色标签用户上传片段，并作混音加工。

以上素材未确认通用再分发许可证，不标为 CC0、MIT 或作者原创。原作品及录音的权利归相应权利人；收录、下载或混音不代表获得了新的授权。详细链接、来源及处理记录见 [台词记录](requested_voice/README.md) 与 [斩击记录](requested_slashes/README.md)。

## Freesound 素材

CC0-1.0 基础录音来自 greyfeather、Merrick079、hedonfire。来源、哈希及加工信息见 [third_party_audio/README.md](third_party_audio/README.md)。CC0 声明仅适用于对应录音和不混入角色片段的派生资源。

## 依赖与构建工具

1.12.0新增咒具OBJ网格、MTL材质、程序绘制材质/灵魂感知图标，以及灶·开粒子遮罩与火焰弓发光网格由本项目制作。咒具造型参考用户提供的漫画/产品展示图；没有把这些参考图片或原版方块纹理作为新咒具素材打包。程序生成器随源代码提供，不改变原作角色设定的权利归属。

Minecraft 与 Forge 通过开发依赖获取，不将游戏本体或完整 Forge 发行版提交进仓库。Gradle Wrapper 与构建依赖受各自许可约束；Gradle 许可见 https://github.com/gradle/gradle/blob/master/LICENSE ，Forge 许可见 https://github.com/MinecraftForge/MinecraftForge/blob/1.20.x/LICENSE.txt 。

本项目是非官方同人模组。若对素材使用有疑问，请通过仓库 Issues 联系维护者。

## 1.7.0起用户提供的Minecraft皮肤（1.9.0起共六张）

六张64×64皮肤由用户提供；源文件及哈希记录见docs/supplied-skins.json。作者与公开再分发许可尚未核验，不将这些图片标为项目原创或MIT素材。除虎皮宿傩定点修改服装，其余按用户图片保留。新增眼罩与手指功能图标为项目程序绘制。1.10.0按项目所有者要求同步至GitHub；未额外确认素材的通用再分发授权。

1.8.0新增觉醒五条皮肤由用户提供，源PNG及其哈希同样记录在docs/supplied-skins.json。未取得新的公开再分发许可，不将其标为项目原创或MIT素材。惠皮宿傩同为用户提供图片，来源文件名、变体与哈希见同一清单。

## 1.10.0魔虚罗新增资源

魔虚罗方块模型、程序绘制UV材质、透明影池及0.24秒轮盘机械短音由本项目制作。生成器为tools/create_mahoraga_assets.py；默认仅需Pillow，可选--audio重建短音需NumPy及soundfile。此说明仅适用于这些新增资源，不改变用户提供皮肤、角色录音或其他第三方素材的权利边界。

## 1.10.7 用户照片角色

`textures/entity/innocent_sun_dog.png` 的正脸来自用户在本次会话提供并要求制作角色的照片，直接裁切后映射到标准玩家头部 UV；服装像素由程序绘制。照片不属于项目 MIT 授权。按项目所有者本次“更新GitHub”的明确要求，将派生角色贴图和实机截图随1.10.7发布；这不构成照片的通用再分发许可。未把整张原始照片收录到仓库。

## 1.10.8 用户提供的第二位照片角色

`sun_dog_servant.png` 的服装正面使用用户左图的黑色橙字上衣裁片，正脸使用用户右图的脸部裁片；其余部分为程序绘制，未展示的裤鞋按黑色处理。两张照片不属于代码MIT许可，整张原始照片未入库。1.10.8最初仅本地制作安装；现按项目所有者“更新github”的明确要求随1.11.0发布派生贴图与游戏截图。此授权不改变照片许可归属。

1.10.8本地脸部修订：按用户新提供照片替换`sun_dog_servant.png`正脸；上衣继续使用此前左图。新照片同样不属于代码MIT许可，未收录整张原始照片。

## 1.13.0 用户提供的甚尔皮肤

`textures/entity/toji.png` 按用户指定原样使用 `531c1f92c7590064.png`，源文件与输出 SHA-256 一致，详见 `docs/supplied-skins.json`。该皮肤不属于代码 MIT 许可；本次先本地制作安装。武器库咒灵的附属模型与程序材质由本项目制作。

## 1.14.0 分段五条语音

200% 茈的蓄力咏唱与发射语音取自用户指定的 Jump Festa 2024 现场转载片段，经人声分离、裁剪和降噪。录音权利仍属原权利人，不纳入代码 MIT 许可。来源、时间段和哈希见
`requested_limitless/purple200-voice.json`。

1.14.1的七段御厨子专用短音效由既有 requested_slashes/launched.mp3、launched2.mp3、landed.mp3 提取瞬态、滤波和整形而来，原素材权利不变，不列为MIT原创音频。处理脚本和哈希见 tools/build_shrine_audio.py 及 requested_slashes/shrine-processed-1.14.1.json。

## 1.15.0 最大功率苍分段原声

最大功率苍的录音由用户提供，来源为 Voicy 的「Maximum Output Blue」。游戏片段与试听来自该录音的人声分离、滤波与裁剪，录音权利仍属原权利人。来源、处理和验证记录见[音频清单](requested_limitless/maximum-blue-prepared/manifest.json)及[制作说明](docs/MAXIMUM_BLUE_AUDIO.md)。原始录音、模型与中间分离文件保存在本地。

游戏中的 `maximum_blue_charge.ogg` 和 `maximum_blue_release.ogg` 分别来自原音0–4.65秒、9.4–11.6秒。后者经用户试听明确确认，追加自适应降噪；仍可能有气流残响。末段试听为 `docs/images/maximum-blue-release-voice.mp3`。不把原始录音或派生文件声明为原创或MIT音频。

## 1.16.0 黑闪与战斗反馈

`sounds/black_flash.ogg` 由 `tools/build_black_flash_sound.py` 程序合成瞬态噪声和下沉低音，没有使用动漫录音或第三方声音采样，属于本项目原创资源。红黑电弧、领域展延和简易领域标记由代码绘制；新增状态图标复用项目既有的 `soul_sight.png`，未引入新第三方素材。
