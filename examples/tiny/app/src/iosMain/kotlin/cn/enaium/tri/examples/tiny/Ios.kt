package cn.enaium.tri.examples.tiny

import cn.enaium.tri.ios.start
import platform.UIKit.UIViewController

public fun startIos(viewController: UIViewController) {
    tinyRuntime().start(viewController)
}
