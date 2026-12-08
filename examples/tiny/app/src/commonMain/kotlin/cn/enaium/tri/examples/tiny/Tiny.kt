package cn.enaium.tri.examples.tiny

import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.examples.tiny.assets.Resources
import cn.enaium.tri.resource.TriResourceProvider

internal fun tinyRuntime(): TriRuntime = TriRuntime(
    config = TriConfig(appId = "cn.enaium.tri.examples.tiny"),
    resources = TriResourceProvider.fromResources(Resources.paths, Resources::readBytes),
)
