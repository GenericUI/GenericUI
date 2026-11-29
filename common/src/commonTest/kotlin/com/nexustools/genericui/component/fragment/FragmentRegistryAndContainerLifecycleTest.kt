package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.shell.Window
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class AlphaDetailFragment(val label: String = "default") : Fragment() {
    var pausedCount: Int = 0
    var stoppedCount: Int = 0
    var destroyedCount: Int = 0

    override fun onPause() {
        super.onPause()
        pausedCount++
    }

    override fun onStop() {
        super.onStop()
        stoppedCount++
    }

    override fun onDestroy() {
        super.onDestroy()
        destroyedCount++
    }
}
private class SecondarySettingsFragment : Fragment()
private class FirstSharedNamedHolder {
    class DuplicateNameFragment : Fragment()
}
private class SecondSharedNamedHolder {
    class DuplicateNameFragment : Fragment()
}

@JestSuite
val fragmentRegistryAndContainerLifecycleSuite: JestSuiteNode = jestSuite("FragmentRegistryAndContainerLifecycleTest") {
    beforeEach {

        FragmentRegistry.clear()

    }

    afterEach {

        FragmentRegistry.clear()

    }


    it("FragmentRegistry resolves IDs routes unambiguous simpleName suffixes and instantiates with args") {

        FragmentRegistry.register(
            fragmentClass = AlphaDetailFragment::class,
            fragmentId = "com.example.AlphaDetailFragment",
            route = "/alpha/detail"
        ) { bundle ->
            AlphaDetailFragment(bundle?.getString("label") ?: "none")
        }
        FragmentRegistry.registerMetadata(
            fragmentClass = SecondarySettingsFragment::class,
            fragmentId = "com.example.SecondarySettingsFragment",
            route = "/settings"
        )

        expect(FragmentRegistry.resolveFragmentId(AlphaDetailFragment::class)).toEqual("com.example.AlphaDetailFragment")
        expect(FragmentRegistry.resolveRoute(AlphaDetailFragment::class)).toEqual("/alpha/detail")

        expect(FragmentRegistry.resolveFragmentClass("com.example.AlphaDetailFragment")).toEqual(AlphaDetailFragment::class)
        expect(FragmentRegistry.resolveFragmentClass("/alpha/detail")).toEqual(AlphaDetailFragment::class)
        expect(FragmentRegistry.resolveFragmentClass("alpha/detail")).toEqual(AlphaDetailFragment::class)
        expect(FragmentRegistry.resolveFragmentClass("AlphaDetailFragment")).toEqual(AlphaDetailFragment::class)
        expect(FragmentRegistry.resolveFragmentClass("settings")).toEqual(SecondarySettingsFragment::class)
        expect(FragmentRegistry.resolveFragmentClass("/settings")).toEqual(SecondarySettingsFragment::class)

        val args = FragmentBundle.of("label" to "Episode 5")
        val instantiated = FragmentRegistry.instantiateByIdOrRoute("/alpha/detail", args) as? AlphaDetailFragment
        expect(instantiated).toBeNotNull(); if (instantiated == null) throw AssertionError("Expected instantiated to be non-null")
        expect(instantiated.label).toEqual("Episode 5")
        expect(instantiated.arguments?.getString("label")).toEqual("Episode 5")

        // Metadata-only fragment without factory returns null on instantiateByIdOrRoute
        expect(FragmentRegistry.instantiateByIdOrRoute("com.example.SecondarySettingsFragment")).toBeNull()

        // Ambiguous simpleName suffix must resolve to null
        FragmentRegistry.registerMetadata(
            FirstSharedNamedHolder.DuplicateNameFragment::class,
            "com.a.DuplicateNameFragment",
            "/dup-a"
        )
        FragmentRegistry.registerMetadata(
            SecondSharedNamedHolder.DuplicateNameFragment::class,
            "com.b.DuplicateNameFragment",
            "/dup-b"
        )
        expect(FragmentRegistry.resolveFragmentClass("DuplicateNameFragment")).toBeNull()
        expect(FragmentRegistry.resolveFragmentClass("com.a.DuplicateNameFragment")).toEqual(FirstSharedNamedHolder.DuplicateNameFragment::class)
        expect(FragmentRegistry.resolveFragmentClass("/dup-b")).toEqual(SecondSharedNamedHolder.DuplicateNameFragment::class)

    }


    it("clearCurrentFragment tears down currentFragment and stacks without disposing host Window") {

        val window = Window(title = "Host Window")
        val container = FragmentContainer(hostWindow = window)
        val first = AlphaDetailFragment("first")
        val second = AlphaDetailFragment("second")

        container.setFragment(first)
        first.performStart()
        first.performResume()
        container.pushFragment(second)
        second.performStart()
        second.performResume()

        expect(container.backStackDepth).toEqual(1)
        expect(container.currentFragment).toEqual(second)
        expect(container.children.contains(second)).toBe(true)

        container.clearCurrentFragment()

        expect(container.currentFragment).toBeNull()
        expect(container.backStackDepth).toEqual(0)
        expect(container.forwardStackDepth).toEqual(0)
        expect(container.children.contains(second)).toBe(false)
        expect(second.fragmentHost).toBeNull()
        expect(second.attachedWindow).toBeNull()
        expect(second.pausedCount).toEqual(1)
        expect(second.stoppedCount).toEqual(1)
        expect(second.destroyedCount).toEqual(1)
        expect(first.destroyedCount).toEqual(1)
        expect(window.isDisposed).toBe(false)

    }
}
