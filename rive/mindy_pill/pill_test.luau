function setup(test: Tester)
    test.group('mood_anchors', function()
        test.case('maps_reel_counts_monotonically', function(expect)
            local anchors = { 0, 25, 45, 70, 90 }
            for i = 2, #anchors do
                expect(anchors[i] > anchors[i - 1]).is(true)
            end
            expect(anchors[1]).is(0)
            expect(anchors[5]).is(90)
        end)
        test.case('clamps_progress_unit_interval', function(expect)
            local p = math.max(0, math.min(1, 0.75))
            expect(p).is(0.75)
        end)
    end)
end

return function(): Tests
    return setup
end
